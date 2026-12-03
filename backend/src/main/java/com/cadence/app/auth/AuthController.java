package com.cadence.app.auth;

import com.cadence.app.users.*;
import com.cadence.app.security.MfaService;
import com.cadence.app.devices.DeviceSessionService;
import com.cadence.app.billing.PlanEntitlements;
import com.cadence.app.billing.PlanCatalog;
import com.cadence.app.subscriptions.SubscriptionRepository;
import com.cadence.app.subscriptions.SubscriptionRecord;
import com.cadence.app.subscriptions.SubscriptionStatus;
import com.cadence.app.subscriptions.SubscriptionPlan;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/auth")
public class AuthController {
    private final AuthService auth; private final UserRepository users; private final RequestRateLimiter limiter; private final boolean registrationEnabled; private final boolean trustCloudflareIp; private final DeviceSessionService devices; private final boolean secureCookies; private final MfaService mfa; private final org.springframework.jdbc.core.JdbcTemplate jdbc; private final SessionEstablishmentHelper sessions; private final SecureRandom random=new SecureRandom();
    public AuthController(AuthService auth,UserRepository users,RequestRateLimiter limiter,
                          @org.springframework.beans.factory.annotation.Value("${app.public-registration-enabled:false}") boolean registrationEnabled,
                          @org.springframework.beans.factory.annotation.Value("${app.security.trust-cf-connecting-ip:false}") boolean trustCloudflareIp,DeviceSessionService devices,
                          @org.springframework.beans.factory.annotation.Value("${server.servlet.session.cookie.secure:true}") boolean secureCookies,MfaService mfa,org.springframework.jdbc.core.JdbcTemplate jdbc,SessionEstablishmentHelper sessions){this.auth=auth;this.users=users;this.limiter=limiter;this.registrationEnabled=registrationEnabled;this.trustCloudflareIp=trustCloudflareIp;this.devices=devices;this.secureCookies=secureCookies;this.mfa=mfa;this.jdbc=jdbc;this.sessions=sessions;}
    public record RegisterRequest(@Email @NotBlank String email,@NotBlank @Size(max=120) String name,@NotBlank @Size(min=12,max=128) String password,String plan,boolean termsAccepted){}
    public record LoginRequest(@Email @NotBlank String email,@NotBlank String password){}
    public record ResetRequest(@NotBlank String token,@NotBlank String password){}
    public record TokenRequest(@NotBlank String token){}
    public record DeleteAccountRequest(@NotBlank String password,@AssertTrue boolean confirmDeletion){}
    @GetMapping("/csrf") public Map<String,String> csrf(CsrfToken token,HttpServletRequest request,HttpServletResponse response){
        boolean found=request.getCookies()!=null&&java.util.Arrays.stream(request.getCookies()).anyMatch(c->"CADENCE_DEVICE".equals(c.getName())&&c.getValue()!=null&&!c.getValue().isBlank());
        if(!found){byte[] bytes=new byte[32];random.nextBytes(bytes);String value=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            org.springframework.http.ResponseCookie cookie=org.springframework.http.ResponseCookie.from("CADENCE_DEVICE",value).httpOnly(true).secure(secureCookies).sameSite("Lax").path("/").maxAge(Duration.ofDays(365)).build();response.addHeader("Set-Cookie",cookie.toString());}
        return Map.of("token",token.getToken());
    }
    @PostMapping("/register") @ResponseStatus(HttpStatus.CREATED)
    public Map<String,String> register(@Valid @RequestBody RegisterRequest r,HttpServletRequest request){
        if(!registrationEnabled) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Public registration is temporarily closed while launch checks are completed.");
        if(!limiter.allow("register-ip",clientIp(request),5,java.time.Duration.ofHours(1))) throw tooMany();
        auth.register(r.email(),r.name(),r.password(),parsePlan(r.plan()),r.termsAccepted());
        return Map.of("message","Account created. Check your email for the verification link before signing in.");
    }
    @PostMapping("/verify-email") public Map<String,String> verify(@Valid @RequestBody TokenRequest request,HttpServletRequest servletRequest){
        if(!limiter.allow("verify-token",request.token(),10,java.time.Duration.ofMinutes(15)) || !limiter.allow("verify-ip",clientIp(servletRequest),30,java.time.Duration.ofMinutes(15))) throw tooMany();
        auth.verifyEmail(request.token());return Map.of("message","Email verified. You can now log in.");
    }
    @PostMapping("/resend-verification") public Map<String,String> resend(@RequestBody Map<String,String> body,HttpServletRequest request){
        String email=body==null?"":body.getOrDefault("email","").trim().toLowerCase(java.util.Locale.ROOT);
        if(!limiter.allow("verify-resend-email",email,3,java.time.Duration.ofMinutes(15)) || !limiter.allow("verify-resend-ip",clientIp(request),10,java.time.Duration.ofMinutes(15))) throw tooMany();
        auth.resendVerification(email);return Map.of("message","If an unverified account matches that address, a verification link will be sent.");
    }
    @PostMapping("/login") public Map<String,Object> login(@Valid @RequestBody LoginRequest r,HttpServletRequest request,HttpServletResponse response){
        String email=r.email().trim().toLowerCase(java.util.Locale.ROOT);
        if(!limiter.allow("login-email",email,10,java.time.Duration.ofMinutes(15)) || !limiter.allow("login-ip",clientIp(request),30,java.time.Duration.ofMinutes(15))) throw tooMany();
        Authentication authentication=auth.authenticate(r.email(),r.password());
        AppUser user=users.findByEmailNormalized(authentication.getName()).orElseThrow();
        if(user.getRole()!=AccountRole.CUSTOMER && user.isMfaEnabled()) {
            String challenge=mfa.createLoginChallenge(user);
            return Map.of("mfaRequired",true,"challengeToken",challenge,"message","Enter the six-digit code from your authenticator app.");
        }
        return establishSession(user,authentication,request,response);
    }
    public record MfaLoginRequest(@NotBlank String challengeToken,@NotBlank @Pattern(regexp="[0-9]{6}") String code){}
    public record MfaBackupLoginRequest(@NotBlank String challengeToken,@NotBlank @Pattern(regexp="[A-Za-z2-7]{16}") String code){}
    @PostMapping("/login/mfa/recovery/backup") public Map<String,Object> completeMfaBackupLogin(@Valid @RequestBody MfaBackupLoginRequest r,HttpServletRequest request,HttpServletResponse response){
        if(!limiter.allow("mfa-backup-login",r.challengeToken(),5,java.time.Duration.ofMinutes(15)) || !limiter.allow("mfa-backup-login-ip",clientIp(request),15,java.time.Duration.ofMinutes(15))) throw tooMany();
        AppUser user=mfa.completeBackupCodeLogin(r.challengeToken(),r.code().toUpperCase(java.util.Locale.ROOT));
        Authentication authentication=new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(user.getUsername(),null,user.getAuthorities());
        return establishSession(user,authentication,request,response);
    }
    @PostMapping("/login/mfa") public Map<String,Object> completeMfaLogin(@Valid @RequestBody MfaLoginRequest r,HttpServletRequest request,HttpServletResponse response){
        if(!limiter.allow("mfa-challenge",r.challengeToken(),5,java.time.Duration.ofMinutes(5)) || !limiter.allow("mfa-login-ip",clientIp(request),20,java.time.Duration.ofMinutes(15))) throw tooMany();
        AppUser user=mfa.completeLoginChallenge(r.challengeToken(),r.code());
        Authentication authentication=new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(user.getUsername(),null,user.getAuthorities());
        return establishSession(user,authentication,request,response);
    }
    public record MfaRecoveryStartRequest(@NotBlank String challengeToken) {}
    public record MfaRecoveryVerifyRequest(@NotBlank String challengeToken,@NotBlank @Pattern(regexp="[0-9]{6}") String code) {}
    @PostMapping("/login/mfa/recovery/email/start") public Map<String,String> startMfaEmailRecovery(@Valid @RequestBody MfaRecoveryStartRequest r,HttpServletRequest request){
        if(!limiter.allow("mfa-recovery-email-start",r.challengeToken(),3,Duration.ofMinutes(15)) || !limiter.allow("mfa-recovery-email-start-ip",clientIp(request),10,Duration.ofMinutes(15))) throw tooMany();
        mfa.startEmailRecovery(r.challengeToken());
        return Map.of("message","If this privileged account is eligible, a recovery code has been sent to its verified email address. The code expires in 10 minutes.");
    }
    @PostMapping("/login/mfa/recovery/email/verify") public Map<String,Object> verifyMfaEmailRecovery(@Valid @RequestBody MfaRecoveryVerifyRequest r,HttpServletRequest request,HttpServletResponse response){
        if(!limiter.allow("mfa-recovery-email-verify",r.challengeToken(),5,Duration.ofMinutes(15)) || !limiter.allow("mfa-recovery-email-verify-ip",clientIp(request),15,Duration.ofMinutes(15))) throw tooMany();
        AppUser user=mfa.completeEmailRecovery(r.challengeToken(),r.code());
        Authentication authentication=new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(user.getUsername(),null,user.getAuthorities());
        return establishSession(user,authentication,request,response);
    }
    @PostMapping("/login/mfa/recovery/mobile/start") public Map<String,String> startMfaMobileRecovery(@Valid @RequestBody MfaRecoveryStartRequest r,HttpServletRequest request){
        if(!limiter.allow("mfa-recovery-mobile-start",r.challengeToken(),3,Duration.ofMinutes(15)) || !limiter.allow("mfa-recovery-mobile-start-ip",clientIp(request),10,Duration.ofMinutes(15))) throw tooMany();
        mfa.startMobileRecovery(r.challengeToken());return Map.of("message","If a verified mobile number is registered, a recovery code has been sent. It expires in 10 minutes.");
    }
    @PostMapping("/login/mfa/recovery/mobile/verify") public Map<String,Object> verifyMfaMobileRecovery(@Valid @RequestBody MfaRecoveryVerifyRequest r,HttpServletRequest request,HttpServletResponse response){
        if(!limiter.allow("mfa-recovery-mobile-verify",r.challengeToken(),5,Duration.ofMinutes(15)) || !limiter.allow("mfa-recovery-mobile-verify-ip",clientIp(request),15,Duration.ofMinutes(15))) throw tooMany();
        AppUser user=mfa.completeMobileRecovery(r.challengeToken(),r.code());Authentication authentication=new org.springframework.security.authentication.UsernamePasswordAuthenticationToken(user.getUsername(),null,user.getAuthorities());return establishSession(user,authentication,request,response);
    }
    private Map<String,Object> establishSession(AppUser user,Authentication authentication,HttpServletRequest request,HttpServletResponse response){
        return sessions.establish(user,authentication,request,response);
    }
    @GetMapping("/me") public Map<String,Object> me(Authentication authentication){
        AppUser user=users.findByEmailNormalized(authentication.getName()).orElseThrow();
        return SessionEstablishmentHelper.userSummary(user);
    }
    @GetMapping("/privacy-summary") public Map<String,Object> privacySummary(Authentication authentication){
        AppUser user=users.findByEmailNormalized(authentication.getName()).orElseThrow();
        Map<String,Object> row=jdbc.queryForMap("select terms_accepted_at, marketing_consent_at, email_verified_at, created_at from app_user where id=?",user.getId());
        Map<String,Object> out=new java.util.LinkedHashMap<>();
        out.put("termsAcceptedAt",row.get("terms_accepted_at")==null?null:row.get("terms_accepted_at").toString());
        out.put("marketingConsentAt",row.get("marketing_consent_at")==null?null:row.get("marketing_consent_at").toString());
        out.put("marketingConsentGranted",row.get("marketing_consent_at")!=null);
        out.put("emailVerifiedAt",row.get("email_verified_at")==null?null:row.get("email_verified_at").toString());
        out.put("accountCreatedAt",row.get("created_at")==null?null:row.get("created_at").toString());
        return out;
    }
    @PutMapping("/marketing-consent") @org.springframework.transaction.annotation.Transactional public Map<String,Object> updateMarketingConsent(@RequestBody Map<String,Boolean> body,Authentication authentication){
        boolean granted=Boolean.TRUE.equals(body==null?null:body.get("marketingConsent"));
        AppUser user=users.findByEmailNormalized(authentication.getName()).orElseThrow();
        jdbc.update("update app_user set marketing_consent_at="+(granted?"coalesce(marketing_consent_at, now())":"null")+", updated_at=now() where id=?",user.getId());
        jdbc.update("insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values (?,'MARKETING_CONSENT_UPDATED','APP_USER',?,jsonb_build_object('granted',?))",user.getId(),user.getId().toString(),granted);
        return Map.of("marketingConsentGranted",granted,"message",granted?"Optional product updates consent recorded.":"Optional product updates consent withdrawn.");
    }
    @PostMapping("/logout") public Map<String,String> logout(Authentication authentication,HttpServletRequest request,HttpServletResponse response){
        AppUser user=users.findByEmailNormalized(authentication.getName()).orElseThrow();devices.revokeCurrent(user.getId(),cookieValue(request,"CADENCE_DEVICE"));
        new SecurityContextLogoutHandler().logout(request,response,authentication);return Map.of("message","Signed out.");
    }

    @GetMapping("/devices") public java.util.List<Map<String,Object>> devices(Authentication authentication,HttpServletRequest request){AppUser user=users.findByEmailNormalized(authentication.getName()).orElseThrow();return devices.list(user.getId(),cookieValue(request,"CADENCE_DEVICE"));}
    @DeleteMapping("/devices/{deviceId}") public ResponseEntity<Void> revokeDevice(@PathVariable java.util.UUID deviceId,Authentication authentication){AppUser user=users.findByEmailNormalized(authentication.getName()).orElseThrow();devices.revoke(user.getId(),deviceId);return ResponseEntity.noContent().build();}
    @PostMapping("/device-reset") public Map<String,String> resetDevices(@Valid @RequestBody LoginRequest r,HttpServletRequest request){String email=r.email().trim().toLowerCase(java.util.Locale.ROOT);if(!limiter.allow("device-reset-email",email,3,java.time.Duration.ofHours(1))||!limiter.allow("device-reset-ip",clientIp(request),5,java.time.Duration.ofHours(1)))throw tooMany();Authentication verified=auth.authenticate(email,r.password());AppUser user=users.findByEmailNormalized(verified.getName()).orElseThrow();devices.revokeAll(user.getId());jdbc.update("delete from SPRING_SESSION where PRINCIPAL_NAME=?",user.getEmailNormalized());jdbc.update("insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values (?,'DEVICE_SESSIONS_RESET','APP_USER',?,'{}'::jsonb)",user.getId(),user.getId().toString());return Map.of("message","All trusted device sessions have been reset. Sign in again on the device you want to use.");}
    private String cookieValue(HttpServletRequest request,String name){if(request.getCookies()==null)return null;for(jakarta.servlet.http.Cookie c:request.getCookies())if(name.equals(c.getName()))return c.getValue();return null;}

    @PostMapping("/forgot-password") public Map<String,String> forgot(@RequestBody(required=false) Map<String,String> body,HttpServletRequest request){
        String email=body==null?"":body.getOrDefault("email","").trim().toLowerCase(java.util.Locale.ROOT);
        if(!limiter.allow("password-reset-email",email,3,java.time.Duration.ofMinutes(15)) || !limiter.allow("password-reset-ip",clientIp(request),10,java.time.Duration.ofMinutes(15))) throw tooMany();
        auth.requestPasswordReset(email);return Map.of("message","If an account matches that address, a reset link will be sent.");
    }
    @PostMapping("/reset-password") public Map<String,String> reset(@Valid @RequestBody ResetRequest r,HttpServletRequest request){
        if(!limiter.allow("reset-token",r.token(),10,java.time.Duration.ofMinutes(15)) || !limiter.allow("reset-ip",clientIp(request),10,java.time.Duration.ofMinutes(15))) throw tooMany();
        auth.resetPassword(r.token(),r.password());return Map.of("message","Password changed. Please log in again.");
    }
    @DeleteMapping("/account") public ResponseEntity<Void> deleteAccount(@Valid @RequestBody DeleteAccountRequest request,Authentication authentication,HttpServletRequest servletRequest,HttpServletResponse response){
        auth.deleteAccount(authentication.getName(),request.password());
        new SecurityContextLogoutHandler().logout(servletRequest,response,authentication);
        return ResponseEntity.noContent().build();
    }
    private String clientIp(HttpServletRequest request){
        if(trustCloudflareIp){String cf=request.getHeader("CF-Connecting-IP");if(cf!=null&&!cf.isBlank()&&cf.length()<=64)return cf.trim();}
        return request.getRemoteAddr()==null?"unknown":request.getRemoteAddr();
    }
    private org.springframework.web.server.ResponseStatusException tooMany(){return new org.springframework.web.server.ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many attempts. Please wait before trying again.");}
    private SubscriptionPlan parsePlan(String p){
        if(p==null||p.isBlank())return SubscriptionPlan.FREE;
        SubscriptionPlan requested=PlanCatalog.fromSlug(p);
        if(PlanCatalog.get(requested).studentOnly()) throw new IllegalArgumentException("Student pricing must be unlocked after independent 18+ student verification.");
        return requested;
    }
}
