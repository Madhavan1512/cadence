package com.cadence.app.billing;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import java.util.Locale;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Signed callback endpoint for SheerID student eligibility decisions.
 * Never approves student pricing unless age 18+ and current enrolment are both verified.
 */
@RestController
@RequestMapping("/api/webhooks/sheerid")
public class StudentVerificationWebhookController {
    private final String webhookSecret;
    private final ObjectMapper mapper;
    private final JdbcTemplate jdbc;

    public StudentVerificationWebhookController(
            @Value("${app.student-verification.sheerid-webhook-secret:}") String webhookSecret,
            ObjectMapper mapper,
            JdbcTemplate jdbc) {
        this.webhookSecret = webhookSecret;
        this.mapper = mapper;
        this.jdbc = jdbc;
    }

    @PostMapping
    @Transactional
    public ResponseEntity<?> receive(
            @RequestBody String raw,
            @RequestHeader(value = "X-SheerID-Signature", required = false) String signature) {
        if (raw == null || raw.length() > 250_000) return ResponseEntity.status(413).build();
        if (webhookSecret == null || webhookSecret.isBlank() || signature == null || signature.isBlank()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        if (!constantTimeEquals(hmac(raw), signature)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        final JsonNode root;
        try { root = mapper.readTree(raw); }
        catch (Exception invalid) { return ResponseEntity.badRequest().body("Invalid payload"); }

        String ref = root.path("verificationRef").asText("");
        if (ref.isBlank()) ref = root.path("verificationId").asText("");
        if (ref.isBlank()) return ResponseEntity.badRequest().body("Missing verification reference");

        boolean adult18Plus = root.path("adult18Plus").asBoolean(false);
        boolean currentEnrollment = root.path("currentEnrollment").asBoolean(false);
        String outcome = root.path("status").asText("").toUpperCase(Locale.ROOT);
        String nextStatus = ("VERIFIED".equals(outcome) && adult18Plus && currentEnrollment)
                ? "VERIFIED"
                : ("REJECTED".equals(outcome) ? "REJECTED" : "REVIEW_REQUIRED");

        Instant validUntil = "VERIFIED".equals(nextStatus)
                ? Instant.now().plus(365, ChronoUnit.DAYS)
                : null;

        int updated = jdbc.update("""
            update student_verification
               set status = ?,
                   adult_18plus_verified_at = case when ? then coalesce(adult_18plus_verified_at, now()) else null end,
                   current_enrollment_verified_at = case when ? then coalesce(current_enrollment_verified_at, now()) else null end,
                   verified_until = ?,
                   updated_at = now()
             where provider = 'SHEERID' and provider_reference = ? and consent_recorded_at is not null
            """, nextStatus, adult18Plus, currentEnrollment,
            validUntil == null ? null : java.sql.Timestamp.from(validUntil), ref);

        if (updated == 0) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND).body("Verification reference not found");
        }
        UUID userId = jdbc.query("select user_id from student_verification where provider='SHEERID' and provider_reference=?",
                rs -> rs.next() ? rs.getObject(1, UUID.class) : null, ref);
        jdbc.update(
                "insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values (?,'STUDENT_VERIFICATION_DECISION','STUDENT_VERIFICATION',?,jsonb_build_object('status',?))",
                userId, ref, nextStatus);
        return ResponseEntity.ok().build();
    }

    private String hmac(String raw) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(webhookSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) { throw new IllegalStateException(e); }
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        try {
            return MessageDigest.isEqual(
                    expected.getBytes(StandardCharsets.US_ASCII),
                    actual.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII));
        } catch (Exception e) { return false; }
    }
}
