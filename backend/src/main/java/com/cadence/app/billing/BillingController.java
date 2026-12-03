package com.cadence.app.billing;

import com.cadence.app.subscriptions.*;
import com.cadence.app.users.*;
import com.cadence.app.auth.RequestRateLimiter;
import java.time.Instant;
import java.time.Duration;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController @RequestMapping("/api/billing")
public class BillingController {
    private final UserRepository users;
    private final SubscriptionRepository subs;
    private final RazorpayClient razorpay;
    private final SubscriptionSyncService syncService;
    private final RequestRateLimiter limiter;
    private final JdbcTemplate jdbc;
    private final boolean checkoutEnabled;

    public BillingController(UserRepository users, SubscriptionRepository subs, RazorpayClient razorpay,
                             SubscriptionSyncService syncService,
                             RequestRateLimiter limiter, JdbcTemplate jdbc,
                             @org.springframework.beans.factory.annotation.Value("${app.billing.checkout-enabled:false}") boolean checkoutEnabled) {
        this.users=users; this.subs=subs; this.razorpay=razorpay; this.syncService=syncService; this.limiter=limiter; this.jdbc=jdbc; this.checkoutEnabled=checkoutEnabled;
    }

    /** Public pricing catalogue. Checkout still verifies the matching provider plan server-side. */
    @GetMapping("/catalog") public List<Map<String,Object>> catalog() { return PlanCatalog.publicCatalogue(); }

    @GetMapping("/subscription") public Map<String,Object> subscription(Authentication a) {
        AppUser u=user(a); return describe(current(u));
    }

    @GetMapping("/entitlements") public Map<String,Object> entitlements(Authentication a) {
        AppUser user=user(a); SubscriptionRecord s=current(user);
        Map<String,Object> result=new LinkedHashMap<>(PlanEntitlements.forPlan(s.getPlan(),s.getStatus()));
        result.put("plan",s.getPlan().name()); result.put("status",s.getStatus().name());
        boolean paid=SubscriptionLifecycle.canUsePaidFeatures(s.getStatus());
        SubscriptionPlan suggested=nextTier(s.getPlan());
        Instant now=Instant.now();
        Instant firstPromptAt=user.getCreatedAt().plus(Duration.ofDays(paid?30:14));
        boolean due=user.getLastUpgradePromptAt()==null ? !now.isBefore(firstPromptAt)
            : user.getLastUpgradePromptAt().isBefore(now.minus(Duration.ofDays(paid?30:14)));
        boolean show=suggested!=null && due && (paid || s.getStatus()==SubscriptionStatus.FREE || s.getStatus()==SubscriptionStatus.EXPORT_GRACE || s.getStatus()==SubscriptionStatus.PAST_DUE);
        result.put("upgradePromptEligible",suggested!=null);
        result.put("showUpgradePrompt",show);
        if(show && suggested!=null) {
            PlanCatalog.PlanSpec offer=PlanCatalog.get(suggested);
            result.put("upgradeSuggestion",Map.of("plan",suggested.name(),"slug",offer.slug(),"name",offer.name(),"priceInr",offer.pricePaise()/100.0,"billingLabel",offer.billingLabel(),"features",offerFeatures(offer)));
        }
        return result;
    }

    @PostMapping("/checkout") @Transactional
    public Map<String,Object> checkout(Authentication a,@RequestBody(required=false) Map<String,String> body) {
        AppUser u=user(a); lockAccount(u);
        if(!checkoutEnabled) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Checkout is not enabled yet. The price catalogue is still awaiting owner approval and payment-provider testing.");
        if(!limiter.allow("billing-checkout",u.getEmailNormalized(),4,Duration.ofMinutes(15)))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many checkout attempts. Please wait before trying again.");
        SubscriptionRecord s=current(u);
        String requested=body==null?null:body.get("plan");
        boolean canChooseNewPlan=Set.of(SubscriptionStatus.FREE,SubscriptionStatus.CANCELLED,SubscriptionStatus.EXPORT_GRACE,SubscriptionStatus.PAST_DUE).contains(s.getStatus());
        if(canChooseNewPlan) {
            if(s.getProviderSubscriptionRef()!=null) razorpay.cancelSubscription(s.getProviderSubscriptionRef(),false);
            s.setPlan(parsePlan(requested));
            s.setStatus(SubscriptionStatus.PENDING_SETUP);
            clearCheckoutState(s);
        } else if(s.getStatus()==SubscriptionStatus.PENDING_SETUP && requested!=null && (s.getProviderCheckoutUrl()==null||s.getProviderCheckoutUrl().isBlank())) {
            s.setPlan(parsePlan(requested));
        }
        if(s.getPlan()==SubscriptionPlan.FREE) throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Choose a paid plan before starting checkout.");
        if(s.getStatus()!=SubscriptionStatus.PENDING_SETUP) throw new ResponseStatusException(HttpStatus.CONFLICT,"This account already has a trial or subscription. Manage or cancel the current plan before changing products.");
        if(PlanCatalog.get(s.getPlan()).studentOnly() && !studentVerified(u.getId()))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,"The Student Annual plan is available only after the adult (18+) student verification provider confirms eligibility.");
        if(s.getProviderCheckoutUrl()!=null&&!s.getProviderCheckoutUrl().isBlank()) {
            Map<String,Object> existing=new LinkedHashMap<>();
            existing.put("checkoutUrl",s.getProviderCheckoutUrl()); existing.put("trialEndsAt",s.getTrialEndsAt());
            existing.put("trialEligible",s.getTrialUsedAt()==null); existing.put("plan",s.getPlan().name());
            existing.put("planName",PlanCatalog.get(s.getPlan()).name());
            existing.put("message","Continue the existing secure payment-method authorisation."); return existing;
        }
        Instant now=Instant.now(); boolean trialEligible=s.getTrialUsedAt()==null;
        Instant starts=trialEligible?now.plus(SubscriptionLifecycle.TRIAL_LENGTH):null;
        RazorpayClient.Checkout checkout=razorpay.createSubscription(s.getPlan(),u.getId(),u.getEmail(),starts);
        PlanCatalog.PlanSpec spec=PlanCatalog.get(s.getPlan());
        s.setPaymentProvider("RAZORPAY"); s.setProviderSubscriptionRef(checkout.subscriptionRef());
        s.setProviderCheckoutUrl(checkout.checkoutUrl()); s.setProviderCheckoutCreatedAt(now);
        s.setProviderPlanRef(checkout.planId()); s.setQuotedAmountMinor(spec.pricePaise()); s.setQuotedCurrency(spec.currency());
        s.setTrialStartedAt(trialEligible?now:null); s.setTrialEndsAt(starts); s.setCurrentPeriodEndsAt(starts);
        Map<String,Object> response=new LinkedHashMap<>();
        response.put("checkoutUrl",checkout.checkoutUrl()); response.put("trialEndsAt",starts);
        response.put("trialEligible",trialEligible); response.put("plan",s.getPlan().name());
        response.put("planName",spec.name()); response.put("pricePaise",spec.pricePaise());
        response.put("currency",spec.currency()); response.put("billingMonths",spec.billingMonths());
        response.put("message",trialEligible
            ?"Complete payment-method authorisation. The 30-day trial begins after provider confirmation; the first recurring charge follows the displayed trial end date."
            :"Your previous trial has been used. The provider will display the selected recurring price and first charge timing before you authorise.");
        return response;
    }

    @PostMapping("/upgrade-prompt-seen") @Transactional
    public Map<String,String> upgradePromptSeen(Authentication a) {
        AppUser user=user(a); user.setLastUpgradePromptAt(Instant.now()); return Map.of("message","Preference saved.");
    }

    @PostMapping("/sync") @Transactional
    public Map<String,Object> sync(Authentication a) {
        AppUser u=user(a); lockAccount(u);
        if(!checkoutEnabled) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Payment provider sync is disabled until checkout is enabled.");
        if(!limiter.allow("billing-sync",u.getEmailNormalized(),6,Duration.ofMinutes(5)))
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Too many sync checks. Please wait before trying again.");
        SubscriptionRecord s=current(u);
        if(s.getProviderSubscriptionRef()==null||s.getProviderSubscriptionRef().isBlank()) return describe(s);
        syncService.reconcile(s,u.getId());
        return describe(s);
    }

    @PostMapping("/cancel") @Transactional
    public Map<String,Object> cancel(Authentication a) {
        AppUser u=user(a); lockAccount(u); SubscriptionRecord s=current(u);
        if(s.getStatus()!=SubscriptionStatus.TRIALING && s.getStatus()!=SubscriptionStatus.ACTIVE)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"There is no active trial or paid subscription to cancel.");
        if(s.getProviderSubscriptionRef()==null)
            throw new ResponseStatusException(HttpStatus.CONFLICT,"The payment provider has not confirmed a subscription reference yet.");
        razorpay.cancelSubscription(s.getProviderSubscriptionRef(),true); s.setCancelAtPeriodEnd(true);
        return Map.of("message","Cancellation requested. Access remains available through the current trial or paid period confirmed by the payment provider.");
    }

    private boolean studentVerified(UUID userId) {
        Boolean verified=jdbc.queryForObject("select exists(select 1 from student_verification where user_id=? and provider in ('SHEERID','DIGILOCKER_NAD') and status='VERIFIED' and verified_until > now() and adult_18plus_verified_at is not null and current_enrollment_verified_at is not null and consent_recorded_at is not null)",Boolean.class,userId);
        return Boolean.TRUE.equals(verified);
    }
    private SubscriptionPlan parsePlan(String slug) {
        try { return PlanCatalog.fromSlug(slug); }
        catch(IllegalArgumentException e) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST,e.getMessage()); }
    }
    private void clearCheckoutState(SubscriptionRecord s) {
        s.setProviderSubscriptionRef(null); s.setProviderCheckoutUrl(null); s.setProviderCheckoutCreatedAt(null);
        s.setProviderPlanRef(null); s.setQuotedAmountMinor(null); s.setQuotedCurrency(null);
        s.setTrialStartedAt(null); s.setTrialEndsAt(null); s.setExportGraceEndsAt(null);
        s.setCurrentPeriodEndsAt(null); s.setCancelAtPeriodEnd(false);
    }
    private AppUser user(Authentication a) {
        if(a==null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        AppUser found=users.findByEmailNormalized(a.getName()).orElseThrow(()->new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if(found.getRole()!=AccountRole.CUSTOMER) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Billing controls are not available to support or administrator accounts.");
        return found;
    }
    private void lockAccount(AppUser user) { jdbc.queryForObject("select id from app_user where id=? for update", UUID.class, user.getId()); }
    private SubscriptionPlan nextTier(SubscriptionPlan current) {
        return switch(current) {
            case FREE, MONTHLY, QUARTERLY, HALF_YEAR, ANNUAL, STUDENT -> SubscriptionPlan.ESSENTIAL_MONTHLY;
            case ESSENTIAL_MONTHLY -> SubscriptionPlan.PLUS_MONTHLY;
            case ESSENTIAL_ANNUAL, STUDENT_ESSENTIAL_ANNUAL -> SubscriptionPlan.PLUS_ANNUAL;
            case PLUS_MONTHLY -> SubscriptionPlan.PRO_MONTHLY;
            case PLUS_ANNUAL -> SubscriptionPlan.PRO_ANNUAL;
            case PRO_MONTHLY, PRO_ANNUAL -> null;
        };
    }
    private List<String> offerFeatures(PlanCatalog.PlanSpec spec) {
        List<String> features=new ArrayList<>();
        features.add(spec.maxWorkspaces()+" workspaces"); features.add(spec.maxActiveDevices()+" browser profiles");
        features.add(spec.maxRoutines()+" routines"); features.add(spec.maxGoals()+" goals"); features.add(spec.maxHabits()+" habits");
        if(spec.advancedInsights()) features.add(spec.insightHistoryDays()+"-day progress history");
        if(spec.crossWorkspaceInsights()) features.add("Cross-workspace insights");
        return List.copyOf(features);
    }
    private SubscriptionRecord current(AppUser u) {
        return subs.findFirstByUserIdOrderByCreatedAtDesc(u.getId()).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Subscription not found."));
    }
    private Map<String,Object> describe(SubscriptionRecord s) {
        PlanCatalog.PlanSpec spec=PlanCatalog.get(s.getPlan());
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("plan",s.getPlan().name()); m.put("planName",spec.name()); m.put("tier",spec.tier());
        m.put("pricePaise",s.getQuotedAmountMinor()!=null?s.getQuotedAmountMinor():spec.pricePaise());
        m.put("currency",s.getQuotedCurrency()!=null?s.getQuotedCurrency():spec.currency());
        m.put("billingMonths",spec.billingMonths()); m.put("status",s.getStatus().name());
        m.put("trialStartedAt",s.getTrialStartedAt()); m.put("trialEndsAt",s.getTrialEndsAt());
        m.put("exportGraceEndsAt",s.getExportGraceEndsAt()); m.put("currentPeriodEndsAt",s.getCurrentPeriodEndsAt());
        m.put("cancelAtPeriodEnd",s.isCancelAtPeriodEnd()); m.put("trialAlreadyUsed",s.getTrialUsedAt()!=null);
        m.put("canUsePaidFeatures",SubscriptionLifecycle.canUsePaidFeatures(s.getStatus()));
        return m;
    }
}
