package com.cadence.app.security;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.util.Map;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;
import com.cadence.app.auth.RequestRateLimiter;
import com.cadence.app.auth.AuthService;
import java.time.Duration;

@RestController
@RequestMapping("/api/auth/mfa")
public class MfaController {
    private final MfaService mfa; private final RequestRateLimiter limiter; private final AuthService auth;
    public MfaController(MfaService mfa, RequestRateLimiter limiter, AuthService auth) { this.mfa = mfa; this.limiter = limiter; this.auth = auth; }
    public record SetupRequest(@NotBlank String password) {}
    public record CodeRequest(@NotBlank @Pattern(regexp="[0-9]{6}") String code) {}
    public record PhoneSetupRequest(@NotBlank String password,@NotBlank @Pattern(regexp="\\+[1-9][0-9]{7,14}") String phone) {}
    public record BackupCodeRequest(@NotBlank String password,@NotBlank @Pattern(regexp="[0-9]{6}") String code) {}
    @PostMapping("/setup") public Map<String,String> setup(@Valid @RequestBody SetupRequest body, Authentication actor, HttpServletRequest request) {
        if (!limiter.allow("mfa-setup",actor.getName(),3,Duration.ofHours(1)) || !limiter.allow("mfa-setup-ip",request.getRemoteAddr(),10,Duration.ofHours(1))) throw tooMany();
        auth.authenticate(actor.getName(),body.password());
        return mfa.beginEnrollment(actor.getName());
    }
    @PostMapping("/confirm") public Map<String,Object> confirm(@Valid @RequestBody CodeRequest request, Authentication actor, HttpServletRequest servletRequest) {
        if (!limiter.allow("mfa-confirm",actor.getName(),5,Duration.ofMinutes(15)) || !limiter.allow("mfa-confirm-ip",servletRequest.getRemoteAddr(),15,Duration.ofMinutes(15))) throw tooMany();
        return mfa.confirmEnrollment(actor.getName(),request.code());
    }
    @PostMapping("/disable") public Map<String,Object> disable(@Valid @RequestBody CodeRequest request, Authentication actor, HttpServletRequest servletRequest) {
        if (!limiter.allow("mfa-disable",actor.getName(),3,Duration.ofHours(1)) || !limiter.allow("mfa-disable-ip",servletRequest.getRemoteAddr(),10,Duration.ofHours(1))) throw tooMany();
        return mfa.disable(actor.getName(),request.code());
    }
    @PostMapping("/backup-codes") public Map<String,Object> generateBackupCodes(@Valid @RequestBody BackupCodeRequest body,Authentication actor,HttpServletRequest request) {
        if(!limiter.allow("mfa-backup-codes",actor.getName(),2,Duration.ofHours(1))||!limiter.allow("mfa-backup-codes-ip",request.getRemoteAddr(),5,Duration.ofHours(1)))throw tooMany();
        auth.authenticate(actor.getName(),body.password());
        return Map.of("codes",mfa.generateBackupCodes(actor.getName(),body.code()),"message","Save these ten one-time backup codes somewhere secure. They are shown only once; generating new codes invalidates every previous unused code.");
    }
    @PostMapping("/phone/start") public Map<String,String> phoneStart(@Valid @RequestBody PhoneSetupRequest body,Authentication actor,HttpServletRequest request) {
        if(!limiter.allow("mfa-phone-start",actor.getName(),3,Duration.ofHours(1))||!limiter.allow("mfa-phone-start-ip",request.getRemoteAddr(),10,Duration.ofHours(1)))throw tooMany();
        auth.authenticate(actor.getName(),body.password());mfa.beginPhoneVerification(actor.getName(),body.phone());return Map.of("message","A verification code was sent to the supplied mobile number.");
    }
    @PostMapping("/phone/confirm") public Map<String,String> phoneConfirm(@Valid @RequestBody CodeRequest body,Authentication actor,HttpServletRequest request) {
        if(!limiter.allow("mfa-phone-confirm",actor.getName(),5,Duration.ofMinutes(15))||!limiter.allow("mfa-phone-confirm-ip",request.getRemoteAddr(),15,Duration.ofMinutes(15)))throw tooMany();
        mfa.confirmPhoneVerification(actor.getName(),body.code());return Map.of("verified", "true", "message","Mobile recovery number verified.");
    }
    private org.springframework.web.server.ResponseStatusException tooMany() { return new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.TOO_MANY_REQUESTS,"Too many authenticator attempts. Wait before trying again."); }
}
