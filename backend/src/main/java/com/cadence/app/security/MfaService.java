package com.cadence.app.security;

import com.cadence.app.users.AccountRole;
import com.cadence.app.users.AppUser;
import com.cadence.app.users.UserRepository;
import com.cadence.app.auth.MailDeliveryService;
import com.cadence.app.auth.SmsDeliveryService;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MfaService {
    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final SecureRandom random = new SecureRandom();
    private final byte[] encryptionKey;
    private final MailDeliveryService mail;
    private final SmsDeliveryService sms;
    private final byte[] otpPepper;

    public MfaService(UserRepository users, JdbcTemplate jdbc, MailDeliveryService mail, SmsDeliveryService sms,
        @Value("${app.security.mfa-encryption-key:}") String encodedKey,
        @Value("${app.security.rate-limit-hash-secret:}") String otpPepper) {
        this.users = users; this.jdbc = jdbc; this.mail = mail; this.sms = sms;
        if (otpPepper == null || otpPepper.length() < 32) throw new IllegalStateException("RATE_LIMIT_HASH_SECRET must contain at least 32 characters.");
        this.otpPepper = otpPepper.getBytes(StandardCharsets.UTF_8);
        byte[] parsed = new byte[0];
        if (encodedKey != null && !encodedKey.isBlank()) {
            try { parsed = Base64.getDecoder().decode(encodedKey); }
            catch (IllegalArgumentException e) { throw new IllegalStateException("MFA_ENCRYPTION_KEY must be base64-encoded 32-byte key material."); }
            if (parsed.length != 32) throw new IllegalStateException("MFA_ENCRYPTION_KEY must decode to exactly 32 bytes.");
        }
        this.encryptionKey = parsed;
    }

    public boolean isEnabled(String email) { return users.findByEmailNormalized(email.trim().toLowerCase(java.util.Locale.ROOT)).map(AppUser::isMfaEnabled).orElse(false); }

    @Transactional public Map<String,String> beginEnrollment(String email) {
        AppUser user = privilegedUser(email);
        if (user.isMfaEnabled()) throw new IllegalArgumentException("Authenticator protection is already enabled. Disable it with a valid current code before replacing it.");
        byte[] secret = new byte[20]; random.nextBytes(secret);
        String base32 = Totp.encodeBase32(secret);
        user.setMfaPendingSecretCiphertext(encrypt(base32));
        String label = java.net.URLEncoder.encode(user.getEmailNormalized(), StandardCharsets.UTF_8);
        String uri = "otpauth://totp/Workspace%20Admin:" + label + "?secret=" + base32 + "&issuer=Workspace%20Admin&algorithm=SHA1&digits=6&period=30";
        return Map.of("secret", base32, "otpauthUri", uri, "message", "Add this account to an authenticator app, then confirm with the current six-digit code. The secret is shown only during setup.");
    }

    @Transactional public Map<String,Object> confirmEnrollment(String email, String code) {
        AppUser user = privilegedUser(email);
        String pending = user.getMfaPendingSecretCiphertext();
        if (pending == null) throw new IllegalArgumentException("Start authenticator setup before confirming it.");
        String secret = decrypt(pending);
        if (!Totp.verify(secret, code, Instant.now())) throw new IllegalArgumentException("The authenticator code is invalid or expired.");
        user.setMfaSecretCiphertext(pending); user.setMfaPendingSecretCiphertext(null); user.setMfaEnabledAt(Instant.now());
        audit(user, "PRIVILEGED_MFA_ENABLED");
        return Map.of("enabled", true, "message", "Authenticator protection is enabled for this account.");
    }

    @Transactional public Map<String,Object> disable(String email, String code) {
        AppUser user = privilegedUser(email);
        if (!user.isMfaEnabled() || !Totp.verify(decrypt(user.getMfaSecretCiphertext()), code, Instant.now()))
            throw new IllegalArgumentException("The authenticator code is invalid.");
        user.setMfaSecretCiphertext(null); user.setMfaPendingSecretCiphertext(null); user.setMfaEnabledAt(null);
        jdbc.update("delete from mfa_login_challenge where user_id=?", user.getId());
        jdbc.update("delete from mfa_backup_code where user_id=?", user.getId());
        audit(user, "PRIVILEGED_MFA_DISABLED");
        return Map.of("enabled", false, "message", "Authenticator protection has been disabled.");
    }

    @Transactional public String createLoginChallenge(AppUser user) {
        if (!user.isMfaEnabled()) throw new IllegalArgumentException("Authenticator protection is not enabled.");
        byte[] bytes = new byte[32]; random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        jdbc.update("insert into mfa_login_challenge(user_id,token_hash,expires_at) values (?,?,now()+interval '5 minutes')", user.getId(), hash(raw));
        return raw;
    }

    @Transactional public AppUser completeLoginChallenge(String raw, String code) {
        if (raw == null || raw.length() < 32 || raw.length() > 200) throw new IllegalArgumentException("The sign-in challenge is invalid or expired.");
        UUID userId;
        try {
            userId = jdbc.queryForObject("select user_id from mfa_login_challenge where token_hash=? and used_at is null and expires_at>now() for update", UUID.class, hash(raw));
        } catch (org.springframework.dao.EmptyResultDataAccessException e) {
            throw new IllegalArgumentException("The sign-in challenge is invalid or expired.");
        }
        AppUser user = users.findById(userId).orElseThrow(() -> new IllegalArgumentException("The sign-in challenge is invalid or expired."));
        if (!user.isMfaEnabled() || !Totp.verify(decrypt(user.getMfaSecretCiphertext()), code, Instant.now()))
            throw new IllegalArgumentException("The authenticator code is invalid.");
        int used = jdbc.update("update mfa_login_challenge set used_at=now() where user_id=? and token_hash=? and used_at is null", userId, hash(raw));
        if (used != 1) throw new IllegalArgumentException("The sign-in challenge has already been used.");
        return user;
    }

    /** Issues a short-lived email recovery code for an already authenticated-password MFA challenge. */
    @Transactional public void beginPhoneVerification(String email, String phone) {
        AppUser user = privilegedUser(email);
        if (phone == null || !phone.matches("\\+[1-9][0-9]{7,14}")) throw new IllegalArgumentException("Enter a valid mobile number in international E.164 format, for example +919876543210.");
        String code=String.format(java.util.Locale.ROOT,"%06d",random.nextInt(1_000_000));
        jdbc.update("delete from mfa_phone_verification where user_id=?",user.getId());
        jdbc.update("insert into mfa_phone_verification(user_id,phone_e164,otp_hash,expires_at) values (?,?,?,now()+interval '10 minutes')",user.getId(),phone,hashOtp(code));
        sms.send(phone,"Your Cadence mobile verification code is "+code+". It expires in 10 minutes.");
    }

    @Transactional public void confirmPhoneVerification(String email,String code) {
        AppUser user=privilegedUser(email); String phone; String otpHash;
        try { Map<String,Object> row=jdbc.queryForMap("select phone_e164,otp_hash from mfa_phone_verification where user_id=? and used_at is null and expires_at>now() for update",user.getId()); phone=(String)row.get("phone_e164");otpHash=(String)row.get("otp_hash"); }
        catch(org.springframework.dao.EmptyResultDataAccessException e){throw new IllegalArgumentException("The mobile verification code is invalid or expired.");}
        if(code==null||!code.matches("[0-9]{6}")||!MessageDigest.isEqual(hashOtp(code).getBytes(StandardCharsets.US_ASCII),otpHash.getBytes(StandardCharsets.US_ASCII)))throw new IllegalArgumentException("The mobile verification code is invalid or expired.");
        jdbc.update("update mfa_phone_verification set used_at=now() where user_id=? and used_at is null",user.getId());
        user.setPhoneE164(phone);user.setPhoneVerifiedAt(Instant.now());audit(user,"PRIVILEGED_MOBILE_RECOVERY_CONTACT_VERIFIED");
    }

    /** Generate ten one-time backup codes after re-authentication with the password and current TOTP. */
    @Transactional public java.util.List<String> generateBackupCodes(String email, String currentCode) {
        AppUser user = privilegedUser(email);
        if (!user.isMfaEnabled() || !Totp.verify(decrypt(user.getMfaSecretCiphertext()), currentCode, Instant.now()))
            throw new IllegalArgumentException("The authenticator code is invalid.");
        jdbc.update("delete from mfa_backup_code where user_id=?", user.getId());
        java.util.List<String> codes = new java.util.ArrayList<>();
        for (int i = 0; i < 10; i++) {
            String code = BackupCodeSupport.generate(random);
            // RFC 4648 Base32 avoids visually confusing punctuation; persist only a keyed digest.
            codes.add(code);
            jdbc.update("insert into mfa_backup_code(user_id,code_hash) values (?,?)", user.getId(), BackupCodeSupport.digest(code, otpPepper));
        }
        audit(user, "PRIVILEGED_MFA_BACKUP_CODES_REGENERATED");
        return java.util.List.copyOf(codes);
    }

    /** Consume a single backup code without disabling the user's authenticator. */
    @Transactional public AppUser completeBackupCodeLogin(String rawChallenge, String code) {
        if (rawChallenge == null || rawChallenge.length() < 32 || rawChallenge.length() > 200 || !BackupCodeSupport.isValid(code))
            throw new IllegalArgumentException("The backup code is invalid or expired.");
        AppUser user = challengeUser(rawChallenge);
        String digest = BackupCodeSupport.digest(code, otpPepper);
        int consumed = jdbc.update("update mfa_backup_code set used_at=now() where user_id=? and code_hash=? and used_at is null", user.getId(), digest);
        if (consumed != 1) throw new IllegalArgumentException("The backup code is invalid or has already been used.");
        jdbc.update("update mfa_login_challenge set used_at=now() where user_id=? and token_hash=? and used_at is null", user.getId(), hash(rawChallenge));
        audit(user, "PRIVILEGED_MFA_BACKUP_CODE_USED");
        return user;
    }

    @Transactional public void startMobileRecovery(String rawChallenge) {
        AppUser user=challengeUser(rawChallenge);
        if(user.getPhoneE164()==null||user.getPhoneVerifiedAt()==null)throw new IllegalArgumentException("No verified mobile recovery number is registered for this account.");
        String code=String.format(java.util.Locale.ROOT,"%06d",random.nextInt(1_000_000));
        jdbc.update("delete from mfa_recovery_challenge where user_id=?",user.getId());
        jdbc.update("insert into mfa_recovery_challenge(user_id,challenge_token_hash,otp_hash,channel,expires_at) values (?,?,?,'MOBILE',now()+interval '10 minutes')",user.getId(),hash(rawChallenge),hashOtp(code));
        sms.send(user.getPhoneE164(),"Your Cadence account recovery code is "+code+". It expires in 10 minutes.");
        audit(user,"PRIVILEGED_MFA_MOBILE_RECOVERY_REQUESTED");
    }

    @Transactional public AppUser completeMobileRecovery(String rawChallenge,String code) {
        return completeOtpRecovery(rawChallenge,code,"MOBILE");
    }
    private AppUser completeOtpRecovery(String rawChallenge,String code,String channel) {
        if(rawChallenge==null||rawChallenge.length()<32||rawChallenge.length()>200||code==null||!code.matches("[0-9]{6}"))throw new IllegalArgumentException("The recovery code is invalid or expired.");
        AppUser user=challengeUser(rawChallenge);String otpHash;
        try{otpHash=jdbc.queryForObject("select otp_hash from mfa_recovery_challenge where user_id=? and challenge_token_hash=? and channel=? and used_at is null and expires_at>now() for update",String.class,user.getId(),hash(rawChallenge),channel);}
        catch(org.springframework.dao.EmptyResultDataAccessException e){throw new IllegalArgumentException("The recovery code is invalid or expired.");}
        if(!MessageDigest.isEqual(hashOtp(code).getBytes(StandardCharsets.US_ASCII),otpHash.getBytes(StandardCharsets.US_ASCII)))throw new IllegalArgumentException("The recovery code is invalid or expired.");
        int consumed=jdbc.update("update mfa_recovery_challenge set used_at=now() where user_id=? and challenge_token_hash=? and channel=? and used_at is null",user.getId(),hash(rawChallenge),channel);
        if(consumed!=1)throw new IllegalArgumentException("The recovery code has already been used.");
        user.setMfaSecretCiphertext(null);user.setMfaPendingSecretCiphertext(null);user.setMfaEnabledAt(null);
        jdbc.update("delete from mfa_login_challenge where user_id=?",user.getId());
        jdbc.update("delete from mfa_backup_code where user_id=?",user.getId());
        audit(user,"PRIVILEGED_MFA_RECOVERED_BY_"+channel+"_OTP");return user;
    }

    @Transactional public void startEmailRecovery(String rawChallenge) {
        AppUser user = challengeUser(rawChallenge);
        String code = String.format(java.util.Locale.ROOT, "%06d", random.nextInt(1_000_000));
        jdbc.update("delete from mfa_recovery_challenge where user_id=?", user.getId());
        jdbc.update("insert into mfa_recovery_challenge(user_id,challenge_token_hash,otp_hash,channel,expires_at) values (?,?,?,'EMAIL',now()+interval '10 minutes')",
            user.getId(), hash(rawChallenge), hashOtp(code));
        mail.send(user.getEmail(), "Cadence privileged account recovery code", "Your Cadence recovery code is " + code + ". It expires in 10 minutes. If you did not request this, ignore this message.", "privileged_mfa_recovery");
        audit(user, "PRIVILEGED_MFA_EMAIL_RECOVERY_REQUESTED");
    }

    @Transactional public AppUser completeEmailRecovery(String rawChallenge, String code) {
        return completeOtpRecovery(rawChallenge,code,"EMAIL");
    }

    private AppUser challengeUser(String raw) {
        if (raw == null || raw.length() < 32 || raw.length() > 200) throw new IllegalArgumentException("The sign-in challenge is invalid or expired.");
        try {
            UUID id = jdbc.queryForObject("select user_id from mfa_login_challenge where token_hash=? and used_at is null and expires_at>now() for update", UUID.class, hash(raw));
            AppUser user = users.findById(id).orElseThrow();
            if (!user.isMfaEnabled() || user.getRole() == AccountRole.CUSTOMER) throw new IllegalArgumentException("The sign-in challenge is invalid or expired.");
            return user;
        } catch (org.springframework.dao.EmptyResultDataAccessException e) { throw new IllegalArgumentException("The sign-in challenge is invalid or expired."); }
    }

    private AppUser privilegedUser(String email) {
        AppUser user = users.findByEmailNormalized(email.trim().toLowerCase(java.util.Locale.ROOT)).orElseThrow();
        if (user.getRole() == AccountRole.CUSTOMER) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "Authenticator management is available to Support and Administrator accounts.");
        return user;
    }
    private void audit(AppUser user, String action) {
        jdbc.update("insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values (?,?,'APP_USER',?, '{}'::jsonb)", user.getId(), action, user.getId().toString());
    }
    private String encrypt(String plain) {
        if (encryptionKey.length != 32) throw new IllegalStateException("MFA is not configured. Set MFA_ENCRYPTION_KEY to a base64-encoded 32-byte secret in the server secret manager.");
        try {
            byte[] nonce = new byte[12]; random.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(encryptionKey, "AES"), new GCMParameterSpec(128, nonce));
            byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[nonce.length + encrypted.length]; System.arraycopy(nonce,0,combined,0,nonce.length); System.arraycopy(encrypted,0,combined,nonce.length,encrypted.length);
            return Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) { throw new IllegalStateException("Could not protect the authenticator secret.", e); }
    }
    private String decrypt(String encoded) {
        if (encryptionKey.length != 32) throw new IllegalStateException("MFA encryption is not configured on this server.");
        try {
            byte[] combined = Base64.getDecoder().decode(encoded); if (combined.length < 29) throw new IllegalArgumentException();
            byte[] nonce = java.util.Arrays.copyOfRange(combined,0,12), ciphertext = java.util.Arrays.copyOfRange(combined,12,combined.length);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding"); cipher.init(Cipher.DECRYPT_MODE,new SecretKeySpec(encryptionKey,"AES"),new GCMParameterSpec(128,nonce));
            return new String(cipher.doFinal(ciphertext),StandardCharsets.UTF_8);
        } catch (Exception e) { throw new IllegalStateException("Could not decrypt the authenticator secret; check MFA_ENCRYPTION_KEY.",e); }
    }
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 3600000L)
    public void cleanExpiredChallenges() { jdbc.update("delete from mfa_login_challenge where expires_at < now() - interval '1 day' or used_at < now() - interval '1 day'"); jdbc.update("delete from mfa_recovery_challenge where expires_at < now() - interval '1 day' or used_at < now() - interval '1 day'"); jdbc.update("delete from mfa_phone_verification where expires_at < now() - interval '1 day' or used_at < now() - interval '1 day'"); }

    private String hashOtp(String otp) {
        try { Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(otpPepper,"HmacSHA256"));return HexFormat.of().formatHex(mac.doFinal(otp.getBytes(StandardCharsets.US_ASCII))); }
        catch(Exception e){throw new IllegalStateException("Could not protect recovery OTP.",e);}
    }
    private static String hash(String raw) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException(e); }
    }
}
