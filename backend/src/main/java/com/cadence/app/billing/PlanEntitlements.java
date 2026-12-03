package com.cadence.app.billing;

import com.cadence.app.subscriptions.*;
import java.util.*;

/** Server-side plan entitlements. Local AI model choice is hardware-led, not price-led. */
public final class PlanEntitlements {
    private PlanEntitlements() {}

    public static Map<String,Object> forPlan(SubscriptionPlan plan, SubscriptionStatus status) {
        boolean paid = SubscriptionLifecycle.canUsePaidFeatures(status);
        PlanCatalog.PlanSpec selected = paid ? PlanCatalog.get(plan) : PlanCatalog.get(SubscriptionPlan.FREE);
        Map<String,Object> map = new LinkedHashMap<>();
        map.put("accessTier", paid ? selected.tier() : "FREE");
        map.put("maxWorkspaces", selected.maxWorkspaces());
        map.put("maxActiveDevices", selected.maxActiveDevices());
        map.put("maxRoutines", selected.maxRoutines());
        map.put("maxGoals", selected.maxGoals());
        map.put("maxHabits", selected.maxHabits());
        map.put("maxLifeMixCategories", selected.maxLifeMixCategories());
        map.put("fullModules", selected.fullModules());
        map.put("routineLab", selected.routineLab());
        map.put("routineLabModes", selected.routineLabModes());
        map.put("advancedInsights", selected.advancedInsights());
        map.put("crossWorkspaceInsights", selected.crossWorkspaceInsights());
        map.put("insightHistoryDays", selected.insightHistoryDays());
        map.put("dataExport", true);
        map.put("aiModelChoice", "DEVICE_COMPATIBILITY");
        map.put("aiModelChoiceIndependentOfPlan", true);
        map.put("planCode", plan.name());
        map.put("planName", PlanCatalog.get(plan).name());
        map.put("tier", paid ? selected.tier() : "FREE");
        map.put("pricePaise", PlanCatalog.get(plan).pricePaise());
        map.put("currency", PlanCatalog.get(plan).currency());
        map.put("billingMonths", PlanCatalog.get(plan).billingMonths());
        map.put("features", features(selected));
        return map;
    }

    /** Compatibility helper for old callers and tests. */
    public static Map<String,Object> forStatus(SubscriptionStatus status) {
        return forPlan(SubscriptionLifecycle.canUsePaidFeatures(status) ? SubscriptionPlan.ANNUAL : SubscriptionPlan.FREE,status);
    }

    private static List<String> features(PlanCatalog.PlanSpec s) {
        if (s.tier().equals("FREE")) return List.of("single_workspace","single_active_device","limited_planner_items","module_previews","basic_insights","data_export","local_ai_model_choice");
        List<String> f = new ArrayList<>(List.of("multi_workspace","multi_device_sync","expanded_planner_limits","full_modules","routine_lab","data_import_export","local_ai_model_choice"));
        if (s.advancedInsights()) f.add("advanced_insights_" + s.insightHistoryDays() + "_days");
        if (s.crossWorkspaceInsights()) f.add("cross_workspace_insights");
        return List.copyOf(f);
    }
}
