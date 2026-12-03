package com.cadence.app.security;

import com.cadence.app.auth.RequestRateLimiter;
import com.cadence.app.auth.SessionEstablishmentHelper;
import com.cadence.app.users.AppUser;
import com.cadence.app.users.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth/passkeys")
public class PasskeyController {
    private final PasskeyService passkeys;
    private final UserRepository users;
    private final RequestRateLimiter limiter;
    private final SessionEstablishmentHelper sessions;
    private final boolean trustCloudflareIp;

    public PasskeyController(
            PasskeyService passkeys,
            UserRepository users,
            RequestRateLimiter limiter,
            SessionEstablishmentHelper sessions,
            @Value("${app.security.trust-cf-connecting-ip:false}") boolean trustCloudflareIp) {
        this.passkeys = passkeys;
        this.users = users;
        this.limiter = limiter;
        this.sessions = sessions;
        this.trustCloudflareIp = trustCloudflareIp;
    }

    @GetMapping
    public List<Map<String, Object>> list(Authentication auth) {
        return passkeys.listPasskeys(current(auth));
    }

    @PostMapping("/register/options")
    public Map<String, Object> registerOptions(Authentication auth, HttpServletRequest request) {
        AppUser user = current(auth);
        if (!limiter.allow("passkey-reg-opt", user.getEmailNormalized(), 10, Duration.ofMinutes(15))
                || !limiter.allow("passkey-reg-opt-ip", clientIp(request), 25, Duration.ofMinutes(15))) {
            throw tooMany();
        }
        return passkeys.createRegistrationOptions(user);
    }

    @PostMapping("/register/verify")
    public Map<String, Object> registerVerify(
            Authentication auth,
            @RequestParam(required = false) String challengeToken,
            @RequestBody String body,
            HttpServletRequest request) {
        AppUser user = current(auth);
        if (!limiter.allow("passkey-reg-verify", user.getEmailNormalized(), 10, Duration.ofMinutes(15))
                || !limiter.allow("passkey-reg-verify-ip", clientIp(request), 25, Duration.ofMinutes(15))) {
            throw tooMany();
        }
        String token = resolveToken(challengeToken, body);
        return passkeys.verifyRegistration(user, token, body);
    }

    @DeleteMapping("/{credentialId}")
    public ResponseEntity<Void> delete(@PathVariable String credentialId, Authentication auth) {
        passkeys.deletePasskey(current(auth), credentialId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/login/options")
    public Map<String, Object> loginOptions(@RequestBody(required = false) Map<String, String> body, HttpServletRequest request) {
        if (!limiter.allow("passkey-login-opt-ip", clientIp(request), 30, Duration.ofMinutes(15))) {
            throw tooMany();
        }
        String email = body == null ? null : body.get("email");
        return passkeys.createLoginOptions(email);
    }

    @PostMapping("/login/verify")
    public Map<String, Object> loginVerify(
            @RequestParam(required = false) String challengeToken,
            @RequestBody String body,
            HttpServletRequest request,
            HttpServletResponse response) {
        if (!limiter.allow("passkey-login-verify-ip", clientIp(request), 30, Duration.ofMinutes(15))) {
            throw tooMany();
        }
        String token = resolveToken(challengeToken, body);
        AppUser user = passkeys.verifyLogin(token, body);
        Authentication authentication = new UsernamePasswordAuthenticationToken(user.getUsername(), null, user.getAuthorities());
        return sessions.establish(user, authentication, request, response);
    }

    private AppUser current(Authentication auth) {
        if (auth == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return users.findByEmailNormalized(auth.getName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
    }

    private String resolveToken(String queryToken, String rawBody) {
        if (queryToken != null && !queryToken.isBlank()) return queryToken;
        try {
            var mapper = new tools.jackson.databind.ObjectMapper();
            var node = mapper.readTree(rawBody);
            String bodyToken = node.path("challengeToken").asText("");
            if (!bodyToken.isBlank()) return bodyToken;
        } catch (Exception ignored) { }
        throw new IllegalArgumentException("Missing passkey challenge token.");
    }

    private String clientIp(HttpServletRequest request) {
        if (trustCloudflareIp) {
            String cf = request.getHeader("CF-Connecting-IP");
            if (cf != null && !cf.isBlank() && cf.length() <= 64) return cf.trim();
        }
        return request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
    }

    private ResponseStatusException tooMany() {
        return new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many passkey attempts. Please wait before trying again.");
    }
}
