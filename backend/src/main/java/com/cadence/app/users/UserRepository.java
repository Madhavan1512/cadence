package com.cadence.app.users;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
public interface UserRepository extends JpaRepository<AppUser, UUID> {
    Optional<AppUser> findByEmailNormalized(String emailNormalized);
    boolean existsByEmailNormalized(String emailNormalized);
    Page<AppUser> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
