package com.cadence.app.config;
import com.cadence.app.users.*;
import java.time.Instant;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
@Component
public class AdminBootstrap implements ApplicationRunner {
 private static final Logger log=LoggerFactory.getLogger(AdminBootstrap.class);
 private final UserRepository users;private final PasswordEncoder encoder;private final String email,password;
 public AdminBootstrap(UserRepository users,PasswordEncoder encoder,@Value("${app.security.bootstrap-admin-email:}") String email,@Value("${app.security.bootstrap-admin-password:}") String password){this.users=users;this.encoder=encoder;this.email=email;this.password=password;}
 @Override @Transactional public void run(ApplicationArguments args){
  if(email.isBlank()&&password.isBlank())return;
  if(email.isBlank()||password.length()<16)throw new IllegalStateException("Bootstrap admin requires an email and password of at least 16 characters.");
  String normalized=email.trim().toLowerCase(Locale.ROOT);if(users.existsByEmailNormalized(normalized)){log.info("Bootstrap admin already exists; no account changed.");return;}
  AppUser admin=new AppUser(email,"Cadence Administrator",encoder.encode(password));admin.setRole(AccountRole.ADMIN);admin.setEmailVerifiedAt(Instant.now());users.save(admin);log.warn("Bootstrap administrator created. Remove BOOTSTRAP_ADMIN_* secrets after first successful login.");
 }
}
