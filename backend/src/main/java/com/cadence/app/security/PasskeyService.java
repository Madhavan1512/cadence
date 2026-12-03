package com.cadence.app.security;

import com.cadence.app.users.AppUser;
import com.cadence.app.users.UserRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.webauthn.api.*;
import org.springframework.security.web.webauthn.jackson.WebauthnJackson2Module;
import org.springframework.security.web.webauthn.management.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * WebAuthn / FIDO2 passkey registration and passwordless authentication backed by Spring Security's
 * Webauthn4JRelyingPartyOperations and PostgreSQL credential storage.
 */
@Service
public class PasskeyService {
    private final JdbcTemplate jdbc;
    private final UserRepository users;
    private final JdbcPublicKeyCredentialUserEntityRepository userEntities;
    private final JdbcUserCredentialRepository userCredentials;
    private final Webauthn4JRelyingPartyOperations relyingParty;
    private final ObjectMapper webauthnMapper;
    private final SecureRandom random = new SecureRandom();

    public PasskeyService(
            JdbcTemplate jdbc,
            UserRepository users,
            @Value("${app.public-url:http://localhost:8080}") String publicUrl,
            @Value("${app.allowed-origins:http://localhost:8080}") String allowedOrigins,
            @Value("${app.security.webauthn-rp-id:}") String configuredRpId,
            @Value("${app.security.webauthn-rp-name:Cadence}") String rpName) {
        this.jdbc = jdbc;
        this.users = users;
        this.userEntities = new JdbcPublicKeyCredentialUserEntityRepository(jdbc);
        this.userCredentials = new JdbcUserCredentialRepository(jdbc);

        String rpId = (configuredRpId != null && !configuredRpId.isBlank())
                ? configuredRpId.trim()
                : URI.create(publicUrl.trim()).getHost();
        if (rpId == null || rpId.isBlank()) rpId = "localhost";

        Set<String> origins = new LinkedHashSet<>();
        origins.add(normalizeOrigin(publicUrl));
        for (String origin : allowedOrigins.split(",")) {
            if (!origin.isBlank()) origins.add(normalizeOrigin(origin));
        }

        PublicKeyCredentialRpEntity rp = PublicKeyCredentialRpEntity.builder()
                .id(rpId)
                .name(rpName == null || rpName.isBlank() ? "Cadence" : rpName.trim())
                .build();
        this.relyingParty = new Webauthn4JRelyingPartyOperations(userEntities, userCredentials, rp, origins);
        this.webauthnMapper = new ObjectMapper().registerModule(new WebauthnJackson2Module());
    }

    @Transactional
    public Map<String, Object> createRegistrationOptions(AppUser user) {
        Authentication auth = new UsernamePasswordAuthenticationToken(user.getEmailNormalized(), null, user.getAuthorities());
        PublicKeyCredentialCreationOptions options = relyingParty.createPublicKeyCredentialCreationOptions(
                new ImmutablePublicKeyCredentialCreationOptionsRequest(auth));
        // Ensure a meaningful display name is persisted on the WebAuthn user entity.
        PublicKeyCredentialUserEntity existing = userEntities.findByUsername(user.getEmailNormalized());
        if (existing != null && !Objects.equals(existing.getDisplayName(), user.getDisplayName())) {
            userEntities.save(ImmutablePublicKeyCredentialUserEntity.builder()
                    .id(existing.getId())
                    .name(existing.getName())
                    .displayName(user.getDisplayName())
                    .build());
        }
        String optionsJson = writeJson(options);
        String token = storeChallenge(user.getId(), "REG", optionsJson);
        return Map.of("challengeToken", token, "options", readMap(optionsJson));
    }

    @Transactional
    public Map<String, Object> verifyRegistration(AppUser user, String challengeToken, String rawBody) {
        String optionsJson = consumeChallenge(challengeToken, "REG", user.getId());
        try {
            PublicKeyCredentialCreationOptions options = webauthnMapper.readValue(optionsJson, PublicKeyCredentialCreationOptions.class);
            JsonNode tree = webauthnMapper.readTree(rawBody);
            JsonNode pkNode = tree.has("publicKey") ? tree.get("publicKey") : tree;
            RelyingPartyPublicKey rpKey = webauthnMapper.treeToValue(pkNode, RelyingPartyPublicKey.class);
            CredentialRecord saved = relyingParty.registerCredential(new ImmutableRelyingPartyRegistrationRequest(options, rpKey));
            audit(user.getId(), "PASSKEY_REGISTERED", saved.getCredentialId().toBase64UrlString());
            return describe(saved);
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Could not verify this passkey registration. Check your browser prompt and try again.");
        }
    }

    @Transactional
    public Map<String, Object> createLoginOptions(String optionalEmail) {
        Authentication auth = null;
        if (optionalEmail != null && !optionalEmail.isBlank()) {
            String normalized = optionalEmail.trim().toLowerCase(Locale.ROOT);
            AppUser user = users.findByEmailNormalized(normalized).orElse(null);
            if (user != null) {
                auth = new UsernamePasswordAuthenticationToken(user.getEmailNormalized(), null, user.getAuthorities());
            }
        }
        PublicKeyCredentialRequestOptions options = relyingParty.createCredentialRequestOptions(
                new ImmutablePublicKeyCredentialRequestOptionsRequest(auth));
        String optionsJson = writeJson(options);
        String token = storeChallenge(null, "AUTH", optionsJson);
        return Map.of("challengeToken", token, "options", readMap(optionsJson));
    }

    @Transactional
    public AppUser verifyLogin(String challengeToken, String rawBody) {
        String optionsJson = consumeChallenge(challengeToken, "AUTH", null);
        try {
            PublicKeyCredentialRequestOptions options = webauthnMapper.readValue(optionsJson, PublicKeyCredentialRequestOptions.class);
            JsonNode tree = webauthnMapper.readTree(rawBody);
            JsonNode credNode = tree.has("credential") ? tree.get("credential") : tree;
            PublicKeyCredential<AuthenticatorAssertionResponse> credential = webauthnMapper.convertValue(
                    credNode, new TypeReference<>() {});
            PublicKeyCredentialUserEntity entity = relyingParty.authenticate(new RelyingPartyAuthenticationRequest(options, credential));
            AppUser user = users.findByEmailNormalized(entity.getName())
                    .orElseThrow(() -> new IllegalArgumentException("Passkey account not found."));
            if (!user.isEnabled()) {
                throw new IllegalArgumentException("This account is unverified or disabled.");
            }
            audit(user.getId(), "PASSKEY_LOGIN", credential.getId());
            return user;
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Passkey authentication failed or expired. Try again.");
        }
    }

    public List<Map<String, Object>> listPasskeys(AppUser user) {
        PublicKeyCredentialUserEntity entity = userEntities.findByUsername(user.getEmailNormalized());
        if (entity == null) return List.of();
        return userCredentials.findByUserId(entity.getId()).stream().map(this::describe).toList();
    }

    @Transactional
    public void deletePasskey(AppUser user, String credentialIdBase64Url) {
        PublicKeyCredentialUserEntity entity = userEntities.findByUsername(user.getEmailNormalized());
        if (entity == null) throw new IllegalArgumentException("Passkey not found.");
        Bytes target = Bytes.fromBase64(credentialIdBase64Url);
        CredentialRecord record = userCredentials.findByCredentialId(target);
        if (record == null || !Objects.equals(record.getUserEntityUserId(), entity.getId())) {
            throw new IllegalArgumentException("Passkey not found.");
        }
        userCredentials.delete(target);
        audit(user.getId(), "PASSKEY_REMOVED", credentialIdBase64Url);
    }

    @Transactional
    public void deleteForUser(String emailNormalized) {
        PublicKeyCredentialUserEntity entity = userEntities.findByUsername(emailNormalized);
        if (entity == null) return;
        for (CredentialRecord record : userCredentials.findByUserId(entity.getId())) {
            userCredentials.delete(record.getCredentialId());
        }
        userEntities.delete(entity.getId());
    }

    @Scheduled(fixedDelay = 3600000L)
    public void cleanExpiredChallenges() {
        jdbc.update("delete from passkey_challenge where expires_at < now() - interval '1 day' or used_at < now() - interval '1 day'");
    }

    private Map<String, Object> describe(CredentialRecord r) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("credentialId", r.getCredentialId().toBase64UrlString());
        m.put("label", r.getLabel() == null || r.getLabel().isBlank() ? "Passkey" : r.getLabel());
        m.put("createdAt", r.getCreated() == null ? null : r.getCreated().toString());
        m.put("lastUsedAt", r.getLastUsed() == null ? null : r.getLastUsed().toString());
        m.put("backupEligible", r.isBackupEligible());
        m.put("backupState", r.isBackupState());
        return m;
    }

    private String storeChallenge(UUID userId, String type, String optionsJson) {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        jdbc.update("insert into passkey_challenge(user_id, challenge_type, token_hash, options_json, expires_at) values (?, ?, ?, ?, now() + interval '5 minutes')",
                userId, type, hash(raw), optionsJson);
        return raw;
    }

    private String consumeChallenge(String rawToken, String expectedType, UUID expectedUserId) {
        if (rawToken == null || rawToken.length() < 32 || rawToken.length() > 200) {
            throw new IllegalArgumentException("The passkey challenge is invalid or expired.");
        }
        String tokenHash = hash(rawToken);
        Map<String, Object> row;
        try {
            row = jdbc.queryForMap(
                    "select id, user_id, options_json from passkey_challenge where token_hash=? and challenge_type=? and used_at is null and expires_at>now() for update",
                    tokenHash, expectedType);
        } catch (EmptyResultDataAccessException e) {
            throw new IllegalArgumentException("The passkey challenge is invalid or expired.");
        }
        UUID rowUserId = row.get("user_id") instanceof UUID u ? u : null;
        if (expectedUserId != null && !expectedUserId.equals(rowUserId)) {
            throw new IllegalArgumentException("The passkey challenge does not match this account.");
        }
        int updated = jdbc.update("update passkey_challenge set used_at=now() where id=? and used_at is null", row.get("id"));
        if (updated != 1) throw new IllegalArgumentException("The passkey challenge has already been used.");
        return (String) row.get("options_json");
    }

    private void audit(UUID userId, String action, String targetId) {
        jdbc.update("insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values (?,?,'PASSKEY',?,'{}'::jsonb)",
                userId, action, targetId);
    }

    private String writeJson(Object value) {
        try { return webauthnMapper.writeValueAsString(value); }
        catch (Exception e) { throw new IllegalStateException("Could not serialize passkey options.", e); }
    }

    private Map<String, Object> readMap(String json) {
        try { return webauthnMapper.readValue(json, new TypeReference<>() {}); }
        catch (Exception e) { throw new IllegalStateException("Could not read passkey options.", e); }
    }

    private static String normalizeOrigin(String url) {
        URI uri = URI.create(url.trim());
        int port = uri.getPort();
        return uri.getScheme() + "://" + uri.getHost() + (port > 0 ? ":" + port : "");
    }

    private static String hash(String raw) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
}
