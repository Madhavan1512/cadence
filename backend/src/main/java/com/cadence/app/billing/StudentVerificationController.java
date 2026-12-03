package com.cadence.app.billing;

import com.cadence.app.auth.RequestRateLimiter;
import com.cadence.app.users.AppUser;
import com.cadence.app.users.UserRepository;
import com.cadence.app.users.AccountRole;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/** Student eligibility status & provider initiation (disabled cleanly until partner credentials are configured). */
@RestController
@RequestMapping("/api/student-verification")
public class StudentVerificationController {
    private final UserRepository users;
    private final JdbcTemplate jdbc;
    private final RequestRateLimiter limiter;
    private final String sheerIdProgramUrl;
    private final String sheerIdWebhookSecret;
    private final boolean digiLockerEnabled;

    public StudentVerificationController(
            UserRepository users,
            JdbcTemplate jdbc,
            RequestRateLimiter limiter,
            @Value("${app.student-verification.sheerid-program-url:}") String sheerIdProgramUrl,
            @Value("${app.student-verification.sheerid-webhook-secret:}") String sheerIdWebhookSecret,
            @Value("${app.student-verification.digilocker-enabled:false}") boolean digiLockerEnabled) {
        this.users = users;
        this.jdbc = jdbc;
        this.limiter = limiter;
        this.sheerIdProgramUrl = sheerIdProgramUrl;
        this.sheerIdWebhookSecret = sheerIdWebhookSecret;
        this.digiLockerEnabled = digiLockerEnabled;
    }

    public record StartVerificationRequest(boolean consentAccepted, String countryCode, String institutionName) {}

    @GetMapping("/status")
    public Map<String, Object> status(Authentication authentication) {
        if (authentication == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        AppUser user = users.findByEmailNormalized(authentication.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        if (user.getRole() != AccountRole.CUSTOMER) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Student verification is available only to customer accounts.");

        boolean sheerIdReady = sheerIdProgramUrl != null && !sheerIdProgramUrl.isBlank()
                && sheerIdWebhookSecret != null && !sheerIdWebhookSecret.isBlank();
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("eligible", false);
        response.put("studentOfferAvailable", false);
        response.put("minimumAge", 18);
        response.put("eligibleEducation", "Currently enrolled higher-education students");
        response.put("providerSetup", Map.of(
            "sheerid", Map.of("ready", sheerIdReady, "role", "Primary option where country and segment are supported"),
            "digilockerNad", Map.of("ready", digiLockerEnabled, "role", "India fallback for academic-award verification plus separate current-enrolment evidence")
        ));
        response.put("emailDomainAloneAccepted", false);
        response.put("message", sheerIdReady
            ? "Student verification is enabled via the configured provider."
            : "Student pricing is not open yet. Provider agreements, age and current-enrolment callbacks, consent flows and tests must be completed first.");

        java.util.List<Map<String,Object>> rows = jdbc.queryForList("""
            select provider, status, country_code, verified_until,
                   adult_18plus_verified_at, current_enrollment_verified_at, consent_recorded_at
            from student_verification
            where user_id = ?
            order by updated_at desc, created_at desc
            limit 1
            """, user.getId());
        if (!rows.isEmpty()) {
            Map<String,Object> row=rows.get(0);
            Object adultAt=row.get("adult_18plus_verified_at");
            Object enrollmentAt=row.get("current_enrollment_verified_at");
            Object expiry=row.get("verified_until");
            boolean adult=adultAt!=null;
            boolean currentEnrollment=enrollmentAt!=null;
            boolean unexpired=expiry instanceof java.sql.Timestamp ts && ts.toInstant().isAfter(java.time.Instant.now());
            boolean eligible="VERIFIED".equals(row.get("status")) && adult && currentEnrollment && unexpired && row.get("consent_recorded_at")!=null;
            response.put("eligible",eligible);
            response.put("verificationStatus",row.get("status"));
            response.put("provider",row.get("provider"));
            response.put("countryCode",row.get("country_code"));
            response.put("adultRequirementVerified",adult);
            response.put("currentEnrollmentVerified",currentEnrollment);
            response.put("consentRecorded",row.get("consent_recorded_at")!=null);
            response.put("verifiedUntil",expiry instanceof java.sql.Timestamp ts ? ts.toInstant().toString() : null);
            response.put("studentOfferAvailable",eligible);
        } else {
            response.put("verificationStatus", "NOT_STARTED");
        }
        return response;
    }

    @PostMapping("/sheerid/start")
    @Transactional
    public Map<String, Object> startSheerId(@RequestBody StartVerificationRequest req, Authentication authentication) {
        if (authentication == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        AppUser user = users.findByEmailNormalized(authentication.getName())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (user.getRole() != AccountRole.CUSTOMER) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Student verification is available only to customer accounts.");
        if (!req.consentAccepted()) throw new IllegalArgumentException("Explicit student-verification consent is required before continuing.");
        if (sheerIdProgramUrl == null || sheerIdProgramUrl.isBlank() || sheerIdWebhookSecret == null || sheerIdWebhookSecret.isBlank()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "SheerID partner credentials are not configured yet.");
        }
        if (!limiter.allow("student-verify-start", user.getEmailNormalized(), 5, Duration.ofHours(1))) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many verification attempts. Please wait before trying again.");
        }
        String country = (req.countryCode() == null || !req.countryCode().trim().matches("[A-Za-z]{2}")) ? "IN" : req.countryCode().trim().toUpperCase(java.util.Locale.ROOT);
        String inst = req.institutionName() == null ? null : req.institutionName().trim();
        if (inst != null && inst.length() > 240) inst = inst.substring(0, 240);
        String ref = "sv_" + UUID.randomUUID();
        jdbc.update(
            "insert into student_verification(user_id,provider,provider_reference,country_code,institution_name,status,consent_recorded_at) values (?,'SHEERID',?,?,?,'PENDING',now())",
            user.getId(), ref, country, inst);
        jdbc.update(
            "insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values (?,'STUDENT_VERIFICATION_STARTED','STUDENT_VERIFICATION',?,jsonb_build_object('provider','SHEERID'))",
            user.getId(), ref);
        String separator = sheerIdProgramUrl.contains("?") ? "&" : "?";
        return Map.of("providerReference", ref, "redirectUrl", sheerIdProgramUrl + separator + "externalUserId=" + user.getId() + "&verificationRef=" + ref);
    }
}
