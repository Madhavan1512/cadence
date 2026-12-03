package com.cadence.app.billing;

import static org.junit.jupiter.api.Assertions.*;
import java.util.Map;
import org.junit.jupiter.api.Test;
import com.cadence.app.subscriptions.SubscriptionPlan;
import com.cadence.app.subscriptions.SubscriptionStatus;

class PlanEntitlementsTest {
    @Test void freeIsARealPreviewAndRetainsExport() {
        Map<String,Object> e=PlanEntitlements.forPlan(SubscriptionPlan.FREE,SubscriptionStatus.FREE);
        assertEquals(1,e.get("maxWorkspaces")); assertEquals(1,e.get("maxActiveDevices"));
        assertEquals(5,e.get("maxRoutines")); assertEquals(3,e.get("maxGoals"));
        assertEquals(5,e.get("maxHabits")); assertEquals(3,e.get("maxLifeMixCategories"));
        assertFalse((Boolean)e.get("fullModules")); assertFalse((Boolean)e.get("routineLab"));
        assertFalse((Boolean)e.get("advancedInsights")); assertEquals(Boolean.TRUE,e.get("dataExport"));
        assertEquals("DEVICE_COMPATIBILITY",e.get("aiModelChoice"));
    }
    @Test void annualPlansReceiveHigherCapsThanTheirMonthlyCounterparts() {
        assertTrue((Integer)PlanCatalog.get(SubscriptionPlan.ESSENTIAL_ANNUAL).maxWorkspaces() > PlanCatalog.get(SubscriptionPlan.ESSENTIAL_MONTHLY).maxWorkspaces());
        assertTrue((Integer)PlanCatalog.get(SubscriptionPlan.PLUS_ANNUAL).maxActiveDevices() > PlanCatalog.get(SubscriptionPlan.PLUS_MONTHLY).maxActiveDevices());
        assertTrue(PlanCatalog.get(SubscriptionPlan.PRO_ANNUAL).maxRoutines() > PlanCatalog.get(SubscriptionPlan.PRO_MONTHLY).maxRoutines());
    }
    @Test void tierFeaturesIncreaseWithoutRestrictingLocalAiModelChoice() {
        Map<String,Object> essential=PlanEntitlements.forPlan(SubscriptionPlan.ESSENTIAL_MONTHLY,SubscriptionStatus.ACTIVE);
        Map<String,Object> plus=PlanEntitlements.forPlan(SubscriptionPlan.PLUS_MONTHLY,SubscriptionStatus.ACTIVE);
        Map<String,Object> pro=PlanEntitlements.forPlan(SubscriptionPlan.PRO_MONTHLY,SubscriptionStatus.ACTIVE);
        assertFalse((Boolean)essential.get("advancedInsights"));
        assertTrue((Boolean)plus.get("advancedInsights"));
        assertTrue((Boolean)pro.get("crossWorkspaceInsights"));
        assertEquals(Boolean.TRUE,pro.get("aiModelChoiceIndependentOfPlan"));
    }
    @Test void annualVariantsHaveMoreCapacityAndHigherTiersUnlockInsightsNotLargerAiModels() {
        var essentialMonthly=PlanCatalog.get(SubscriptionPlan.ESSENTIAL_MONTHLY);
        var essentialAnnual=PlanCatalog.get(SubscriptionPlan.ESSENTIAL_ANNUAL);
        var plusMonthly=PlanCatalog.get(SubscriptionPlan.PLUS_MONTHLY);
        var plusAnnual=PlanCatalog.get(SubscriptionPlan.PLUS_ANNUAL);
        var proMonthly=PlanCatalog.get(SubscriptionPlan.PRO_MONTHLY);
        var proAnnual=PlanCatalog.get(SubscriptionPlan.PRO_ANNUAL);
        assertTrue(essentialAnnual.maxWorkspaces()>essentialMonthly.maxWorkspaces());
        assertTrue(plusAnnual.maxGoals()>plusMonthly.maxGoals());
        assertTrue(proAnnual.maxActiveDevices()>proMonthly.maxActiveDevices());
        assertFalse(essentialMonthly.advancedInsights());
        assertTrue(plusMonthly.advancedInsights());
        assertTrue(proMonthly.crossWorkspaceInsights());
        for(var plan : java.util.List.of(SubscriptionPlan.ESSENTIAL_MONTHLY,SubscriptionPlan.PLUS_MONTHLY,SubscriptionPlan.PRO_MONTHLY)) {
            var e=PlanEntitlements.forPlan(plan,SubscriptionStatus.ACTIVE);
            assertEquals(Boolean.TRUE,e.get("aiModelChoiceIndependentOfPlan"));
            assertEquals("DEVICE_COMPATIBILITY",e.get("aiModelChoice"));
        }
    }

    @Test void trialAndActiveUseSelectedPlanButPendingSetupDoesNotUnlockIt() {
        Map<String,Object> trial=PlanEntitlements.forPlan(SubscriptionPlan.PLUS_ANNUAL,SubscriptionStatus.TRIALING);
        Map<String,Object> active=PlanEntitlements.forPlan(SubscriptionPlan.PLUS_ANNUAL,SubscriptionStatus.ACTIVE);
        Map<String,Object> pending=PlanEntitlements.forPlan(SubscriptionPlan.PLUS_ANNUAL,SubscriptionStatus.PENDING_SETUP);
        assertEquals(trial,active); assertEquals("PLUS",trial.get("accessTier"));
        assertEquals("FREE",pending.get("accessTier")); assertEquals(1,pending.get("maxWorkspaces"));
    }
    @Test void studentSkuIsAdultVerifiedOfferAndCatalogIncludesAllSixMainProducts() {
        assertTrue(PlanCatalog.get(SubscriptionPlan.STUDENT_ESSENTIAL_ANNUAL).studentOnly());
        assertEquals(8,PlanCatalog.publicCatalogue().size());
        assertEquals(SubscriptionPlan.PRO_ANNUAL,PlanCatalog.fromSlug("pro-annual"));
    }
}
