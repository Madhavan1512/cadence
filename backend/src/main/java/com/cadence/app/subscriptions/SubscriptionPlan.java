package com.cadence.app.subscriptions;

/**
 * Persisted subscription SKUs. The first six paid values are retained for
 * grandfathered accounts; new purchases use tier + billing-period SKUs.
 */
public enum SubscriptionPlan {
    FREE,
    // Legacy SKUs: keep their original full paid entitlements for existing subscribers.
    MONTHLY, QUARTERLY, HALF_YEAR, ANNUAL, STUDENT,
    // Current catalogue.
    ESSENTIAL_MONTHLY, ESSENTIAL_ANNUAL,
    PLUS_MONTHLY, PLUS_ANNUAL,
    PRO_MONTHLY, PRO_ANNUAL,
    STUDENT_ESSENTIAL_ANNUAL
}
