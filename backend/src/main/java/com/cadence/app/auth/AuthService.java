package com.cadence.app.auth;

import com.cadence.app.subscriptions.*;
import com.cadence.app.billing.RazorpayClient;
import com.cadence.app.security.PasskeyService;
import com.cadence.app.users.*;
import jakarta.transaction.Transactional;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;

@Service
public class AuthService {
    private final UserRepository users; private final AuthTokenRepository tokens; private final SubscriptionRepository subscriptions;
    private final PasswordEncoder encoder; private final AuthenticationManager authenticationManager; private final MailDeliveryService mail; private final JdbcTemplate jdbc; private final RazorpayClient razorpay; private final PasskeyService passkeys;
    private final SecureRandom random=new SecureRandom();
    @Value("${app.public-url:http://localhost:8080}") private String publicUrl;
    public AuthService(UserRepository users, AuthTokenRepository tokens, SubscriptionRepository subscriptions, PasswordEncoder encoder, AuthenticationManager authenticationManager, MailDeliveryService mail, JdbcTemplate jdbc, RazorpayClient razorpay, PasskeyService passkeys){
        this.users=users;this.tokens=tokens;this.subscriptions=subscriptions;this.encoder=encoder;this.authenticationManager=authenticationManager;this.mail=mail;this.jdbc=jdbc;this.razorpay=razorpay;this.passkeys=passkeys;
    }
    @Transactional public void register(String email,String displayName,String password,SubscriptionPlan plan,boolean termsAccepted){
        String normalized=email.trim().toLowerCase(Locale.ROOT);
        if(users.existsByEmailNormalized(normalized)) throw new IllegalArgumentException("An account already exists for this email address.");
        if(!termsAccepted) throw new IllegalArgumentException("You must accept the Terms and Privacy Policy.");
        validatePassword(password);
        AppUser user=new AppUser(email,displayName,encoder.encode(password)); user.setTermsAcceptedAt(Instant.now()); users.saveAndFlush(user);
        jdbc.update("insert into workspace(owner_user_id,name,is_default) values (?, ?, true)", user.getId(), "My workspace");
        SubscriptionPlan requested=plan==null?SubscriptionPlan.FREE:plan;
        if(requested==SubscriptionPlan.STUDENT || requested==SubscriptionPlan.STUDENT_ESSENTIAL_ANNUAL) throw new IllegalArgumentException("Student pricing must be selected after adult student verification is complete.");
        subscriptions.save(new SubscriptionRecord(user.getId(),requested,requested==SubscriptionPlan.FREE?SubscriptionStatus.FREE:SubscriptionStatus.PENDING_SETUP));
        String raw=createToken(user,TokenPurpose.EMAIL_VERIFY,Duration.ofHours(24));
        mail.send(user.getEmail(),"Verify your account","Verify your email: "+publicUrl+"/verify-email.html?token="+raw+"\nThis link expires in 24 hours.","EMAIL_VERIFY");
    }
    @Transactional public void verifyEmail(String raw){
        AuthToken token=findToken(raw,TokenPurpose.EMAIL_VERIFY);
        token.setUsedAt(Instant.now()); token.getUser().setEmailVerifiedAt(Instant.now());
    }
    @Transactional public void resendVerification(String email){
        users.findByEmailNormalized(email.trim().toLowerCase(Locale.ROOT)).filter(user->user.getEmailVerifiedAt()==null).ifPresent(user->{
            tokens.deleteByUserAndPurpose(user.getId(),TokenPurpose.EMAIL_VERIFY);
            String raw=createToken(user,TokenPurpose.EMAIL_VERIFY,Duration.ofHours(24));
            mail.send(user.getEmail(),"Verify your account","Verify your email: "+publicUrl+"/verify-email.html?token="+raw+"\nThis link expires in 24 hours.","EMAIL_VERIFY");
        });
    }
    public Authentication authenticate(String email,String password){
        return authenticationManager.authenticate(new UsernamePasswordAuthenticationToken(email.trim().toLowerCase(Locale.ROOT),password));
    }
    @Transactional public void requestPasswordReset(String email){
        users.findByEmailNormalized(email.trim().toLowerCase(Locale.ROOT)).ifPresent(user->{
            tokens.deleteByUserAndPurpose(user.getId(),TokenPurpose.PASSWORD_RESET);
            String raw=createToken(user,TokenPurpose.PASSWORD_RESET,Duration.ofMinutes(30));
            mail.send(user.getEmail(),"Reset your password","Reset your password: "+publicUrl+"/reset-password.html?token="+raw+"\nThis link expires in 30 minutes.","PASSWORD_RESET");
        });
    }
    @Transactional public void resetPassword(String raw,String newPassword){
        validatePassword(newPassword); AuthToken token=findToken(raw,TokenPurpose.PASSWORD_RESET);
        token.getUser().setPasswordHash(encoder.encode(newPassword)); token.setUsedAt(Instant.now());
        // Revoke all persistent and browser-profile sessions after a credential reset.
        jdbc.update("delete from SPRING_SESSION where PRINCIPAL_NAME=?", token.getUser().getEmailNormalized());
        jdbc.update("delete from mfa_login_challenge where user_id=?", token.getUser().getId());
        jdbc.update("update user_device_session set revoked_at=now() where user_id=? and revoked_at is null", token.getUser().getId());
        jdbc.update("insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values (?,'PASSWORD_RESET_COMPLETED','APP_USER',?,'{}'::jsonb)", token.getUser().getId(), token.getUser().getId().toString());
    }

    @Transactional public void deleteAccount(String email,String password){
        authenticate(email,password); // require recent password confirmation before destructive action.
        AppUser user=users.findByEmailNormalized(email.trim().toLowerCase(Locale.ROOT)).orElseThrow();
        SubscriptionRecord sub=subscriptions.findFirstByUserIdOrderByCreatedAtDesc(user.getId()).orElse(null);
        if(sub!=null && sub.getProviderSubscriptionRef()!=null){
            // Stop future billing before removing the account. Refunds remain a separate provider workflow.
            razorpay.cancelSubscription(sub.getProviderSubscriptionRef(),false);
        }
        jdbc.update("insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values (?, 'ACCOUNT_DELETED','APP_USER',?,jsonb_build_object('source','self_service'))",user.getId(),user.getId().toString());
        jdbc.update("delete from SPRING_SESSION where PRINCIPAL_NAME=?",user.getEmailNormalized());
        passkeys.deleteForUser(user.getEmailNormalized());
        users.delete(user); users.flush();
    }
    private AuthToken findToken(String raw,TokenPurpose purpose){
        if(raw==null||raw.length()<32||raw.length()>200) throw new IllegalArgumentException("This link is invalid or has expired.");
        return tokens.findFirstByTokenHashAndPurposeAndUsedAtIsNull(hash(raw),purpose)
            .filter(t->t.getExpiresAt().isAfter(Instant.now())).orElseThrow(()->new IllegalArgumentException("This link is invalid or has expired."));
    }
    private String createToken(AppUser user,TokenPurpose purpose,Duration ttl){
        byte[] bytes=new byte[32];random.nextBytes(bytes);String raw=Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        tokens.save(new AuthToken(user,hash(raw),purpose,Instant.now().plus(ttl)));return raw;
    }
    private static String hash(String raw){try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
    private static void validatePassword(String password){
        if(password==null||password.length()<12||password.length()>128)throw new IllegalArgumentException("Password must contain 12–128 characters.");
        if(password.chars().noneMatch(Character::isUpperCase)||password.chars().noneMatch(Character::isLowerCase)||password.chars().noneMatch(Character::isDigit))
            throw new IllegalArgumentException("Use at least one uppercase letter, one lowercase letter and one number.");
    }
}
