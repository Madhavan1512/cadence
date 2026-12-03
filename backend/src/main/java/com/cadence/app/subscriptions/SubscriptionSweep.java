package com.cadence.app.subscriptions;

import com.cadence.app.billing.RazorpayClient;
import java.time.Instant;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

@Component
public class SubscriptionSweep {
    private static final Logger log = LoggerFactory.getLogger(SubscriptionSweep.class);
    private static final Duration RENEWAL_SETTLEMENT_BUFFER = Duration.ofMinutes(15);
    private final SubscriptionRepository repo;
    private final RazorpayClient razorpay;
    private final JdbcTemplate jdbc;
    public SubscriptionSweep(SubscriptionRepository repo, RazorpayClient razorpay, JdbcTemplate jdbc) { this.repo = repo; this.razorpay = razorpay; this.jdbc=jdbc; }

    @Scheduled(fixedDelayString = "${app.subscriptions.sweep-ms:60000}")
    @Transactional
    public void sweep() {
        // Transaction-scoped PostgreSQL advisory lock prevents duplicate transitions
        // when more than one backend replica runs the scheduled job.
        Boolean acquired=jdbc.queryForObject("select pg_try_advisory_xact_lock(hashtext('cadence-subscription-sweep')::bigint)",Boolean.class);
        if(!Boolean.TRUE.equals(acquired)) return;
        Instant now = Instant.now();
        // An abandoned checkout never becomes a trial; return it to Free after 24 hours.
        for (SubscriptionRecord s : repo.findByStatusAndProviderCheckoutCreatedAtLessThanEqual(SubscriptionStatus.PENDING_SETUP, now.minus(Duration.ofHours(24)))) {
            String abandonedRef = s.getProviderSubscriptionRef();
            if (abandonedRef != null) try { razorpay.cancelSubscription(abandonedRef, false); }
            catch (Exception e) { log.error("Could not cancel abandoned provider setup; will retry subscriptionId={}", s.getId()); continue; }
            s.markFree();
            restrictToFreeDeviceAllowance(s.getUserId());
            log.info("Uncompleted payment setup returned to Free subscriptionId={}", s.getId());
        }
        Instant renewalCutoff = now.minus(RENEWAL_SETTLEMENT_BUFFER);
        for (SubscriptionRecord s : repo.findByStatusAndTrialEndsAtLessThanEqual(SubscriptionStatus.TRIALING, renewalCutoff)) {
            s.setStatus(SubscriptionStatus.EXPORT_GRACE); s.setExportGraceEndsAt(now.plus(SubscriptionLifecycle.EXPORT_GRACE));
            log.info("Trial ended; export grace started subscriptionId={}", s.getId());
        }
        for (SubscriptionRecord s : repo.findByStatusAndCurrentPeriodEndsAtLessThanEqual(SubscriptionStatus.ACTIVE, renewalCutoff)) {
            s.setStatus(SubscriptionStatus.EXPORT_GRACE); s.setExportGraceEndsAt(now.plus(SubscriptionLifecycle.EXPORT_GRACE));
            log.info("Paid period expired; export grace started subscriptionId={}", s.getId());
        }
        List<SubscriptionRecord> graceDue = new ArrayList<>(repo.findByStatusAndExportGraceEndsAtLessThanEqual(SubscriptionStatus.EXPORT_GRACE, now));
        graceDue.addAll(repo.findByStatusAndExportGraceEndsAtLessThanEqual(SubscriptionStatus.PAST_DUE, now));
        for (SubscriptionRecord s : graceDue) {
            String ref = s.getProviderSubscriptionRef();
            if (ref != null) try { razorpay.cancelSubscription(ref, false); }
            catch (Exception e) { log.error("Provider cancellation failed; keeping export grace and retrying subscriptionId={}", s.getId()); continue; }
            s.markFree();
            restrictToFreeDeviceAllowance(s.getUserId());
            log.info("Subscription downgraded to Free subscriptionId={}", s.getId());
        }
    }

    private void restrictToFreeDeviceAllowance(java.util.UUID userId) {
        // Keep the most recently active trusted browser profile; revoke the rest.
        jdbc.update("""
            update user_device_session set revoked_at=now()
            where user_id=? and revoked_at is null and expires_at>now()
              and id in (
                select id from user_device_session
                where user_id=? and revoked_at is null and expires_at>now()
                order by last_seen_at desc, created_at desc
                offset 1
              )
            """, userId, userId);
    }
}
