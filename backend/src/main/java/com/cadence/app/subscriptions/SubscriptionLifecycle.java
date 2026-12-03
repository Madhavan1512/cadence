package com.cadence.app.subscriptions;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
public final class SubscriptionLifecycle {
    public static final Duration TRIAL_LENGTH=Duration.ofDays(30);
    public static final Duration EXPORT_GRACE=Duration.ofHours(24);
    private SubscriptionLifecycle() {}
    public static SubscriptionStatus statusAt(SubscriptionStatus current, Instant trialStartedAt, Instant paidThrough, Instant graceEndsAt, Instant now) {
        Objects.requireNonNull(current); Objects.requireNonNull(now);
        if (current==SubscriptionStatus.FREE || current==SubscriptionStatus.PENDING_SETUP || current==SubscriptionStatus.CANCELLED) return current;
        if (current==SubscriptionStatus.EXPORT_GRACE || current==SubscriptionStatus.PAST_DUE)
            return graceEndsAt!=null && !now.isBefore(graceEndsAt) ? SubscriptionStatus.FREE : SubscriptionStatus.EXPORT_GRACE;
        if (current==SubscriptionStatus.ACTIVE && paidThrough!=null && now.isBefore(paidThrough)) return SubscriptionStatus.ACTIVE;
        if (current==SubscriptionStatus.ACTIVE && paidThrough!=null && !now.isBefore(paidThrough)) return SubscriptionStatus.EXPORT_GRACE;
        if (current==SubscriptionStatus.TRIALING && trialStartedAt!=null) {
            Instant end=trialStartedAt.plus(TRIAL_LENGTH);
            if (now.isBefore(end)) return SubscriptionStatus.TRIALING;
            return now.isBefore(end.plus(EXPORT_GRACE)) ? SubscriptionStatus.EXPORT_GRACE : SubscriptionStatus.FREE;
        }
        return SubscriptionStatus.FREE;
    }
    public static boolean canUsePaidFeatures(SubscriptionStatus status) { return status==SubscriptionStatus.TRIALING || status==SubscriptionStatus.ACTIVE; }
    public static boolean canExportAllData(SubscriptionStatus status) { return true; }
}
