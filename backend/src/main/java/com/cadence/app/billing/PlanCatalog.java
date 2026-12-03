package com.cadence.app.billing;

import com.cadence.app.subscriptions.SubscriptionPlan;
import java.util.*;

/** One source of truth for new subscription products, public prices and limits. */
public final class PlanCatalog {
    private PlanCatalog() {}

    public record PlanSpec(
        SubscriptionPlan code, String slug, String tier, String name,
        long pricePaise, String currency, int billingMonths,
        int maxWorkspaces, int maxActiveDevices, int maxRoutines,
        int maxGoals, int maxHabits, int maxLifeMixCategories, int insightHistoryDays,
        boolean fullModules, boolean routineLab, List<String> routineLabModes,
        boolean advancedInsights, boolean crossWorkspaceInsights,
        boolean studentOnly, String billingLabel
    ) {
        public Map<String,Object> asPublicMap() {
            Map<String,Object> m = new LinkedHashMap<>();
            m.put("code", code.name()); m.put("slug", slug); m.put("tier", tier);
            m.put("name", name); m.put("pricePaise", pricePaise);
            m.put("priceInr", pricePaise / 100.0); m.put("currency", currency);
            m.put("billingMonths", billingMonths); m.put("billingLabel", billingLabel);
            m.put("maxWorkspaces", maxWorkspaces); m.put("maxActiveDevices", maxActiveDevices);
            m.put("maxRoutines", maxRoutines); m.put("maxGoals", maxGoals);
            m.put("maxHabits", maxHabits); m.put("maxLifeMixCategories", maxLifeMixCategories);
            m.put("insightHistoryDays", insightHistoryDays);
            m.put("fullModules", fullModules); m.put("routineLab", routineLab);
            m.put("routineLabModes", routineLabModes);
            m.put("advancedInsights", advancedInsights);
            m.put("crossWorkspaceInsights", crossWorkspaceInsights);
            m.put("studentOnly", studentOnly);
            return m;
        }
    }

    private static final List<String> BASIC_LAB = List.of("balanced", "focus");
    private static final List<String> FULL_LAB = List.of("balanced", "focus", "earlier", "evening");

    private static PlanSpec spec(SubscriptionPlan code, String slug, String tier, String name,
        long pricePaise, int months, int workspaces, int devices, int routines,
        int goals, int habits, int mix, int insightDays, boolean modules, boolean lab,
        List<String> labModes, boolean insights, boolean crossInsights,
        boolean student, String billingLabel) {
        return new PlanSpec(code,slug,tier,name,pricePaise,"INR",months,workspaces,devices,
            routines,goals,habits,mix,insightDays,modules,lab,labModes,insights,crossInsights,student,billingLabel);
    }

    private static final Map<SubscriptionPlan,PlanSpec> SPECS;
    private static final List<PlanSpec> PUBLIC;
    static {
        EnumMap<SubscriptionPlan,PlanSpec> m = new EnumMap<>(SubscriptionPlan.class);
        m.put(SubscriptionPlan.FREE, spec(SubscriptionPlan.FREE,"free","FREE","Free preview",0,0,1,1,5,3,5,3,0,false,false,List.of(),false,false,false,"Forever"));
        // Monthly and annual variants deliberately have different capacity. Annual includes a commitment bonus.
        m.put(SubscriptionPlan.ESSENTIAL_MONTHLY, spec(SubscriptionPlan.ESSENTIAL_MONTHLY,"essential-monthly","ESSENTIAL","Essential Monthly",24900,1,2,2,50,25,25,10,0,true,true,BASIC_LAB,false,false,false,"per month"));
        m.put(SubscriptionPlan.ESSENTIAL_ANNUAL, spec(SubscriptionPlan.ESSENTIAL_ANNUAL,"essential-annual","ESSENTIAL","Essential Annual",199900,12,3,3,100,40,50,15,0,true,true,FULL_LAB,false,false,false,"per year"));
        m.put(SubscriptionPlan.PLUS_MONTHLY, spec(SubscriptionPlan.PLUS_MONTHLY,"plus-monthly","PLUS","Plus Monthly",39900,1,4,3,200,100,100,25,7,true,true,FULL_LAB,true,false,false,"per month"));
        m.put(SubscriptionPlan.PLUS_ANNUAL, spec(SubscriptionPlan.PLUS_ANNUAL,"plus-annual","PLUS","Plus Annual",319900,12,5,4,300,150,150,40,30,true,true,FULL_LAB,true,false,false,"per year"));
        m.put(SubscriptionPlan.PRO_MONTHLY, spec(SubscriptionPlan.PRO_MONTHLY,"pro-monthly","PRO","Pro Monthly",69900,1,8,4,500,250,250,60,30,true,true,FULL_LAB,true,true,false,"per month"));
        m.put(SubscriptionPlan.PRO_ANNUAL, spec(SubscriptionPlan.PRO_ANNUAL,"pro-annual","PRO","Pro Annual",559900,12,10,5,1000,500,500,100,90,true,true,FULL_LAB,true,true,false,"per year"));
        // Student offer is Essential Annual with an adult-student discount; kept disabled until provider verification is live.
        m.put(SubscriptionPlan.STUDENT_ESSENTIAL_ANNUAL, spec(SubscriptionPlan.STUDENT_ESSENTIAL_ANNUAL,"student-essential-annual","STUDENT","Student Annual",149900,12,3,3,100,40,50,15,0,true,true,FULL_LAB,false,false,true,"per year · verified students 18+"));
        // Grandfathered plans retain the old, generous bundle; do not downgrade existing customers during migration.
        PlanSpec legacy = spec(SubscriptionPlan.ANNUAL,"legacy","LEGACY","Legacy paid plan",0,12,10,5,1000,1000,1000,100,7,true,true,FULL_LAB,true,true,false,"legacy billing");
        for (SubscriptionPlan p : List.of(SubscriptionPlan.MONTHLY,SubscriptionPlan.QUARTERLY,SubscriptionPlan.HALF_YEAR,SubscriptionPlan.ANNUAL,SubscriptionPlan.STUDENT)) {
            int months = switch(p){case MONTHLY->1;case QUARTERLY->3;case HALF_YEAR->6;default->12;};
            m.put(p,new PlanSpec(p,"legacy-"+p.name().toLowerCase(Locale.ROOT),"LEGACY","Legacy "+p.name().replace('_',' '),0,"INR",months,10,5,1000,1000,1000,100,7,true,true,FULL_LAB,true,true,p==SubscriptionPlan.STUDENT,"legacy billing"));
        }
        SPECS = Collections.unmodifiableMap(m);
        PUBLIC = List.of(m.get(SubscriptionPlan.FREE),m.get(SubscriptionPlan.ESSENTIAL_MONTHLY),m.get(SubscriptionPlan.ESSENTIAL_ANNUAL),m.get(SubscriptionPlan.PLUS_MONTHLY),m.get(SubscriptionPlan.PLUS_ANNUAL),m.get(SubscriptionPlan.PRO_MONTHLY),m.get(SubscriptionPlan.PRO_ANNUAL),m.get(SubscriptionPlan.STUDENT_ESSENTIAL_ANNUAL));
    }

    public static PlanSpec get(SubscriptionPlan plan) {
        return SPECS.getOrDefault(plan, SPECS.get(SubscriptionPlan.FREE));
    }
    public static List<Map<String,Object>> publicCatalogue() {
        return PUBLIC.stream().map(PlanSpec::asPublicMap).toList();
    }
    public static SubscriptionPlan fromSlug(String slug) {
        if (slug == null) throw new IllegalArgumentException("Choose a plan.");
        String normalized = slug.trim().toLowerCase(Locale.ROOT);
        return PUBLIC.stream().filter(p -> p.slug().equals(normalized)).map(PlanSpec::code).findFirst()
            .orElseThrow(() -> new IllegalArgumentException("Choose a supported plan from the current catalogue."));
    }
    public static boolean isCurrentPaidPlan(SubscriptionPlan plan) {
        return plan != SubscriptionPlan.FREE && get(plan).tier().equals("LEGACY") == false;
    }
}
