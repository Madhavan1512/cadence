package com.cadence.app.billing;

import com.cadence.app.subscriptions.*;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reconciles local subscription state against Razorpay's authoritative subscription status API. */
@Service
public class SubscriptionSyncService {
    private final RazorpayClient razorpay;
    private final JdbcTemplate jdbc;

    public SubscriptionSyncService(RazorpayClient razorpay, JdbcTemplate jdbc) {
        this.razorpay = razorpay;
        this.jdbc = jdbc;
    }

    @Transactional
    public String reconcile(SubscriptionRecord sub, UUID actorUserId) {
        if (sub.getProviderSubscriptionRef() == null || sub.getProviderSubscriptionRef().isBlank()) {
            throw new IllegalStateException("This subscription has no Razorpay subscription reference.");
        }
        Map<String, Object> remote = razorpay.fetchSubscription(sub.getProviderSubscriptionRef());
        String status = Objects.toString(remote.get("status"), "").toLowerCase(java.util.Locale.ROOT);
        Instant currentEnd = remote.get("current_end") instanceof Number n && n.longValue() > 0
                ? Instant.ofEpochSecond(n.longValue()) : null;
        Instant now = Instant.now();

        switch (status) {
            case "authenticated" -> {
                if (sub.getTrialStartedAt() != null && sub.getTrialEndsAt() != null) {
                    if (sub.getStatus() == SubscriptionStatus.PENDING_SETUP) sub.setStatus(SubscriptionStatus.TRIALING);
                    if (sub.getTrialUsedAt() == null) sub.setTrialUsedAt(now);
                    sub.setProviderCheckoutCreatedAt(null);
                    sub.setCurrentPeriodEndsAt(currentEnd != null && currentEnd.isAfter(now) ? currentEnd : sub.getTrialEndsAt());
                }
            }
            case "active" -> {
                sub.setStatus(SubscriptionStatus.ACTIVE);
                sub.setProviderCheckoutCreatedAt(null);
                if (sub.getTrialStartedAt() != null && sub.getTrialUsedAt() == null) sub.setTrialUsedAt(sub.getTrialStartedAt());
                int months = PlanCatalog.get(sub.getPlan()).billingMonths();
                Instant fallbackEnd = months <= 0 ? now : now.atZone(ZoneOffset.UTC).plusMonths(months).toInstant();
                sub.setCurrentPeriodEndsAt(currentEnd != null && currentEnd.isAfter(now) ? currentEnd : fallbackEnd);
                sub.setExportGraceEndsAt(null);
            }
            case "halted", "pending", "paused" -> {
                sub.setStatus(SubscriptionStatus.PAST_DUE);
                if (sub.getExportGraceEndsAt() == null) sub.setExportGraceEndsAt(now.plus(SubscriptionLifecycle.EXPORT_GRACE));
            }
            case "cancelled", "completed", "expired" -> {
                if (currentEnd != null) sub.setCurrentPeriodEndsAt(currentEnd);
                if (sub.getCurrentPeriodEndsAt() != null && sub.getCurrentPeriodEndsAt().isAfter(now)) {
                    sub.setCancelAtPeriodEnd(true);
                } else if (sub.getStatus() != SubscriptionStatus.FREE) {
                    sub.setStatus(SubscriptionStatus.EXPORT_GRACE);
                    sub.setExportGraceEndsAt(now.plus(SubscriptionLifecycle.EXPORT_GRACE));
                    sub.setProviderSubscriptionRef(null);
                    sub.setProviderCheckoutUrl(null);
                    sub.setProviderCheckoutCreatedAt(null);
                }
            }
            default -> { }
        }
        jdbc.update(
                "insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values (?,'SUBSCRIPTION_RECONCILED','SUBSCRIPTION',?,jsonb_build_object('providerStatus',?))",
                actorUserId, sub.getId().toString(), status);
        return status;
    }
}
