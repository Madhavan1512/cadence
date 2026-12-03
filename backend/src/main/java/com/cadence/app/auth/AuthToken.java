package com.cadence.app.auth;
import com.cadence.app.users.AppUser;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="auth_token")
public class AuthToken {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @ManyToOne(fetch=FetchType.LAZY, optional=false) @JoinColumn(name="user_id") private AppUser user;
    @Column(name="token_hash", nullable=false, unique=true, length=64) private String tokenHash;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=30) private TokenPurpose purpose;
    @Column(name="expires_at", nullable=false) private Instant expiresAt;
    @Column(name="used_at") private Instant usedAt;
    @Column(name="created_at", nullable=false) private Instant createdAt=Instant.now();
    protected AuthToken() {}
    public AuthToken(AppUser user, String tokenHash, TokenPurpose purpose, Instant expiresAt) { this.user=user; this.tokenHash=tokenHash; this.purpose=purpose; this.expiresAt=expiresAt; }
    public AppUser getUser(){ return user; }
    public TokenPurpose getPurpose(){ return purpose; }
    public Instant getExpiresAt(){ return expiresAt; }
    public Instant getUsedAt(){ return usedAt; }
    public void setUsedAt(Instant v){ usedAt=v; }
}
