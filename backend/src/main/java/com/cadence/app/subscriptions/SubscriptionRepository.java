package com.cadence.app.subscriptions;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
public interface SubscriptionRepository extends JpaRepository<SubscriptionRecord, UUID> {
    Optional<SubscriptionRecord> findFirstByUserIdOrderByCreatedAtDesc(UUID userId);
    Optional<SubscriptionRecord> findByProviderSubscriptionRef(String ref);
    List<SubscriptionRecord> findByStatusAndTrialEndsAtLessThanEqual(SubscriptionStatus status, Instant now);
    List<SubscriptionRecord> findByStatusAndProviderCheckoutCreatedAtLessThanEqual(SubscriptionStatus status, Instant cutoff);
    List<SubscriptionRecord> findByStatusAndExportGraceEndsAtLessThanEqual(SubscriptionStatus status, Instant now);
    List<SubscriptionRecord> findByStatusAndCurrentPeriodEndsAtLessThanEqual(SubscriptionStatus status, Instant now);
}
