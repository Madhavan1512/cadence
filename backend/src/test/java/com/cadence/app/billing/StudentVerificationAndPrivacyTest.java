package com.cadence.app.billing;

import static org.junit.jupiter.api.Assertions.*;

import com.cadence.app.admin.AdminController;
import com.cadence.app.auth.AuthController;
import com.cadence.app.users.AccountRole;
import com.cadence.app.users.AppUser;
import com.cadence.app.users.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    properties = {
        "app.student-verification.sheerid-program-url=https://verify.sheerid.example/cadence",
        "app.student-verification.sheerid-webhook-secret=test-sheerid-secret-at-least-32-chars"
    }
)
class StudentVerificationAndPrivacyTest {
    private static final String SHEERID_SECRET = "test-sheerid-secret-at-least-32-chars";

    @Autowired StudentVerificationController studentController;
    @Autowired StudentVerificationWebhookController studentWebhook;
    @Autowired AuthController authController;
    @Autowired AdminController adminController;
    @Autowired UserRepository users;
    @Autowired JdbcTemplate jdbc;

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @Transactional
    void studentVerificationRequiresBoth18PlusAndCurrentEnrollmentAndTracksConsent() throws Exception {
        String email = "student-" + UUID.randomUUID() + "@example.test";
        AppUser student = new AppUser(email, "Student Test", "not-a-login-password");
        student.setRole(AccountRole.CUSTOMER);
        student.setEmailVerifiedAt(Instant.now());
        student.setTermsAcceptedAt(Instant.now());
        users.saveAndFlush(student);

        Authentication auth = new UsernamePasswordAuthenticationToken(email, null, student.getAuthorities());
        var started = studentController.startSheerId(
                new StudentVerificationController.StartVerificationRequest(true, "IN", "Sample University"), auth);
        String ref = (String) started.get("providerReference");
        assertNotNull(ref);

        String badPayload = """
            {"verificationRef":"%s","status":"VERIFIED","adult18Plus":false,"currentEnrollment":true}
            """.formatted(ref);
        assertEquals(HttpStatus.UNAUTHORIZED, studentWebhook.receive(badPayload, "bad").getStatusCode());
        assertEquals(HttpStatus.OK, studentWebhook.receive(badPayload, hmac(badPayload)).getStatusCode());
        assertEquals(false, studentController.status(auth).get("eligible"));

        String validPayload = """
            {"verificationRef":"%s","status":"VERIFIED","adult18Plus":true,"currentEnrollment":true}
            """.formatted(ref);
        assertEquals(HttpStatus.OK, studentWebhook.receive(validPayload, hmac(validPayload)).getStatusCode());
        assertEquals(true, studentController.status(auth).get("eligible"));

        // Privacy summary & marketing consent toggle
        assertEquals(false, authController.privacySummary(auth).get("marketingConsentGranted"));
        authController.updateMarketingConsent(Map.of("marketingConsent", true), auth);
        assertEquals(true, authController.privacySummary(auth).get("marketingConsentGranted"));
        authController.updateMarketingConsent(Map.of("marketingConsent", false), auth);
        assertEquals(false, authController.privacySummary(auth).get("marketingConsentGranted"));

        // Admin billing readiness & audit log
        AppUser admin = new AppUser("adm-" + UUID.randomUUID() + "@example.test", "Admin", "not-a-login-password");
        admin.setRole(AccountRole.ADMIN);
        admin.setEmailVerifiedAt(Instant.now());
        users.saveAndFlush(admin);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(admin.getUsername(), null, admin.getAuthorities()));

        var readiness = adminController.billingReadiness();
        assertEquals(false, readiness.get("checkoutEnabled"));
        assertFalse(adminController.auditEvents().isEmpty());
    }

    private static String hmac(String raw) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SHEERID_SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(raw.getBytes(StandardCharsets.UTF_8)));
    }
}
