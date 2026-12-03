package com.cadence.app.subscriptions;
import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import org.junit.jupiter.api.Test;
class SubscriptionLifecycleTest {
 private final Instant start=Instant.parse("2026-12-01T00:00:00Z");
 @Test void trialRunsForThirtyDays(){assertEquals(SubscriptionStatus.TRIALING,SubscriptionLifecycle.statusAt(SubscriptionStatus.TRIALING,start,null,null,start.plusSeconds(29L*86400)));}
 @Test void exactTrialExpiryBeginsGrace(){assertEquals(SubscriptionStatus.EXPORT_GRACE,SubscriptionLifecycle.statusAt(SubscriptionStatus.TRIALING,start,null,null,start.plusSeconds(30L*86400)));}
 @Test void graceExpiresAfterTwentyFourHours(){Instant grace=start.plusSeconds(31L*86400);assertEquals(SubscriptionStatus.FREE,SubscriptionLifecycle.statusAt(SubscriptionStatus.EXPORT_GRACE,start,null,grace,grace));}
 @Test void activeSubscriptionRemainsActiveBeforePaidThrough(){assertEquals(SubscriptionStatus.ACTIVE,SubscriptionLifecycle.statusAt(SubscriptionStatus.ACTIVE,null,start.plusSeconds(86400),null,start));}
 @Test void activeSubscriptionEntersGraceAtPaidThrough(){assertEquals(SubscriptionStatus.EXPORT_GRACE,SubscriptionLifecycle.statusAt(SubscriptionStatus.ACTIVE,null,start,null,start.plusSeconds(86400)));}
 @Test void pendingSetupNeverReceivesEntitlements(){assertFalse(SubscriptionLifecycle.canUsePaidFeatures(SubscriptionStatus.PENDING_SETUP));}
 @Test void freeAlwaysCanExport(){assertTrue(SubscriptionLifecycle.canExportAllData(SubscriptionStatus.FREE));}
 @Test void cancelledSubscriptionDoesNotReceivePaidEntitlements(){assertFalse(SubscriptionLifecycle.canUsePaidFeatures(SubscriptionStatus.CANCELLED));}
 @Test void pastDueGetsGraceUntilItsDeadline(){Instant grace=start.plusSeconds(3600);assertEquals(SubscriptionStatus.EXPORT_GRACE,SubscriptionLifecycle.statusAt(SubscriptionStatus.PAST_DUE,null,null,grace,start));assertEquals(SubscriptionStatus.FREE,SubscriptionLifecycle.statusAt(SubscriptionStatus.PAST_DUE,null,null,grace,grace));}
 @Test void trialIsNotActiveBeforeProviderAuthentication(){assertFalse(SubscriptionLifecycle.canUsePaidFeatures(SubscriptionStatus.PENDING_SETUP));}
}
