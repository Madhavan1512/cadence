package com.cadence.app.auth;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
public interface AuthTokenRepository extends JpaRepository<AuthToken, UUID> {
    Optional<AuthToken> findFirstByTokenHashAndPurposeAndUsedAtIsNull(String tokenHash, TokenPurpose purpose);
    @Modifying @Query("delete from AuthToken t where t.user.id=:userId and t.purpose=:purpose")
    void deleteByUserAndPurpose(@Param("userId") UUID userId, @Param("purpose") TokenPurpose purpose);
}
