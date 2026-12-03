package com.cadence.app.users;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

@Entity
@Table(name = "app_user")
public class AppUser implements UserDetails {
    @Id @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @Column(nullable = false, length = 320) private String email;
    @Column(name = "email_normalized", nullable = false, unique = true, length = 320) private String emailNormalized;
    @Column(name = "display_name", nullable = false, length = 120) private String displayName;
    @Column(name = "password_hash", nullable = false, length = 255) private String passwordHash;
    @Enumerated(EnumType.STRING) @Column(nullable = false, length = 20) private AccountRole role = AccountRole.CUSTOMER;
    @Column(name = "email_verified_at") private Instant emailVerifiedAt;
    @Column(name = "created_at", nullable = false) private Instant createdAt = Instant.now();
    @Column(name = "updated_at", nullable = false) private Instant updatedAt = Instant.now();
    @Column(name = "disabled_at") private Instant disabledAt;
    @Column(name = "terms_accepted_at") private Instant termsAcceptedAt;
    @Column(name = "last_upgrade_prompt_at") private Instant lastUpgradePromptAt;
    @Column(name = "mfa_secret_ciphertext", columnDefinition = "text") private String mfaSecretCiphertext;
    @Column(name = "mfa_pending_secret_ciphertext", columnDefinition = "text") private String mfaPendingSecretCiphertext;
    @Column(name = "mfa_enabled_at") private Instant mfaEnabledAt;
    @Column(name = "phone_e164", length = 16) private String phoneE164;
    @Column(name = "phone_verified_at") private Instant phoneVerifiedAt;

    protected AppUser() {}
    public AppUser(String email, String displayName, String passwordHash) {
        this.email = email.trim(); this.emailNormalized = email.trim().toLowerCase(Locale.ROOT);
        this.displayName = displayName.trim(); this.passwordHash = passwordHash;
    }
    @PreUpdate void touch() { updatedAt = Instant.now(); }
    public UUID getId() { return id; }
    public String getEmail() { return email; }
    public String getEmailNormalized() { return emailNormalized; }
    public String getDisplayName() { return displayName; }
    public AccountRole getRole() { return role; }
    public void setRole(AccountRole role) { this.role = role; }
    public Instant getEmailVerifiedAt() { return emailVerifiedAt; }
    public void setEmailVerifiedAt(Instant value) { this.emailVerifiedAt = value; }
    public Instant getDisabledAt() { return disabledAt; }
    public void setDisabledAt(Instant value) { this.disabledAt = value; }
    public void setPasswordHash(String value) { this.passwordHash = value; }
    public void setTermsAcceptedAt(Instant value) { this.termsAcceptedAt = value; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastUpgradePromptAt() { return lastUpgradePromptAt; }
    public void setLastUpgradePromptAt(Instant value) { this.lastUpgradePromptAt = value; }
    public String getMfaSecretCiphertext() { return mfaSecretCiphertext; }
    public void setMfaSecretCiphertext(String value) { this.mfaSecretCiphertext = value; }
    public String getMfaPendingSecretCiphertext() { return mfaPendingSecretCiphertext; }
    public void setMfaPendingSecretCiphertext(String value) { this.mfaPendingSecretCiphertext = value; }
    public Instant getMfaEnabledAt() { return mfaEnabledAt; }
    public void setMfaEnabledAt(Instant value) { this.mfaEnabledAt = value; }
    public boolean isMfaEnabled() { return mfaEnabledAt != null && mfaSecretCiphertext != null; }
    public String getPhoneE164() { return phoneE164; }
    public void setPhoneE164(String value) { this.phoneE164 = value; }
    public Instant getPhoneVerifiedAt() { return phoneVerifiedAt; }
    public void setPhoneVerifiedAt(Instant value) { this.phoneVerifiedAt = value; }
    @Override public Collection<? extends GrantedAuthority> getAuthorities() { return List.of(new SimpleGrantedAuthority("ROLE_" + role.name())); }
    @Override public String getPassword() { return passwordHash; }
    @Override public String getUsername() { return emailNormalized; }
    @Override public boolean isAccountNonExpired() { return true; }
    @Override public boolean isAccountNonLocked() { return disabledAt == null; }
    @Override public boolean isCredentialsNonExpired() { return true; }
    @Override public boolean isEnabled() { return emailVerifiedAt != null && disabledAt == null; }
}
