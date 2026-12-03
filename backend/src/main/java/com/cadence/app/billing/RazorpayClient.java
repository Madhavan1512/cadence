package com.cadence.app.billing;

import com.cadence.app.subscriptions.SubscriptionPlan;
import java.time.Instant;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class RazorpayClient {
    private final RestClient client;
    private final String keyId, keySecret;
    private final Map<SubscriptionPlan,String> planIds;

    public RazorpayClient(RestClient.Builder builder,
        @Value("${app.razorpay.key-id:}") String keyId,
        @Value("${app.razorpay.key-secret:}") String keySecret,
        @Value("${app.razorpay.plan-monthly:}") String monthly,
        @Value("${app.razorpay.plan-quarterly:}") String quarterly,
        @Value("${app.razorpay.plan-half-year:}") String halfYear,
        @Value("${app.razorpay.plan-annual:}") String annual,
        @Value("${app.razorpay.plan-student:}") String student,
        @Value("${app.razorpay.plan-essential-monthly:}") String essentialMonthly,
        @Value("${app.razorpay.plan-essential-annual:}") String essentialAnnual,
        @Value("${app.razorpay.plan-plus-monthly:}") String plusMonthly,
        @Value("${app.razorpay.plan-plus-annual:}") String plusAnnual,
        @Value("${app.razorpay.plan-pro-monthly:}") String proMonthly,
        @Value("${app.razorpay.plan-pro-annual:}") String proAnnual,
        @Value("${app.razorpay.plan-student-essential-annual:}") String studentEssentialAnnual) {
        this.keyId=keyId; this.keySecret=keySecret;
        this.client=builder.baseUrl("https://api.razorpay.com/v1")
            .defaultHeaders(h->h.setBasicAuth(keyId,keySecret)).build();
        EnumMap<SubscriptionPlan,String> ids=new EnumMap<>(SubscriptionPlan.class);
        ids.put(SubscriptionPlan.MONTHLY,monthly); ids.put(SubscriptionPlan.QUARTERLY,quarterly);
        ids.put(SubscriptionPlan.HALF_YEAR,halfYear); ids.put(SubscriptionPlan.ANNUAL,annual);
        ids.put(SubscriptionPlan.STUDENT,student);
        ids.put(SubscriptionPlan.ESSENTIAL_MONTHLY,essentialMonthly);
        ids.put(SubscriptionPlan.ESSENTIAL_ANNUAL,essentialAnnual);
        ids.put(SubscriptionPlan.PLUS_MONTHLY,plusMonthly); ids.put(SubscriptionPlan.PLUS_ANNUAL,plusAnnual);
        ids.put(SubscriptionPlan.PRO_MONTHLY,proMonthly); ids.put(SubscriptionPlan.PRO_ANNUAL,proAnnual);
        ids.put(SubscriptionPlan.STUDENT_ESSENTIAL_ANNUAL,studentEssentialAnnual);
        this.planIds=Collections.unmodifiableMap(ids);
    }

    public Checkout createSubscription(SubscriptionPlan plan, UUID userId, String email, Instant billingStartsAt) {
        if(keyId.isBlank()||keySecret.isBlank()) throw new IllegalStateException("Payment gateway is not configured. Add Razorpay test/live credentials and plan IDs to the server secret store.");
        String planId=planIds.getOrDefault(plan,"");
        if(planId.isBlank()) throw new IllegalStateException("The selected plan has no Razorpay plan ID configured.");
        verifyConfiguredPlan(plan,planId);
        Map<String,Object> notes=Map.of("product_code","PERSONAL_PRODUCTIVITY","cadence_user_id",userId.toString(),"cadence_plan",plan.name());
        int months=PlanCatalog.get(plan).billingMonths();
        int cycles=months==12?100:120;
        Map<String,Object> payload=new LinkedHashMap<>(); payload.put("plan_id",planId);
        payload.put("total_count",cycles); payload.put("quantity",1); payload.put("customer_notify",1);
        if(billingStartsAt!=null) payload.put("start_at",billingStartsAt.getEpochSecond());
        payload.put("notes",notes);
        Map<String,Object> result=client.post().uri("/subscriptions").contentType(MediaType.APPLICATION_JSON)
            .body(payload).retrieve().body(new ParameterizedTypeReference<>(){});
        if(result==null||result.get("id")==null) throw new IllegalStateException("Payment provider did not return a subscription reference.");
        String url=Objects.toString(result.get("short_url"),"");
        if(url.isBlank()) throw new IllegalStateException("Payment provider did not return a checkout link.");
        return new Checkout(Objects.toString(result.get("id")),url,planId);
    }

    private void verifyConfiguredPlan(SubscriptionPlan plan,String planId) {
        if(plan==SubscriptionPlan.FREE) throw new IllegalArgumentException("Free is not a recurring payment plan.");
        Map<String,Object> details=client.get().uri("/plans/{id}",planId).retrieve().body(new ParameterizedTypeReference<>(){});
        if(details==null) throw new IllegalStateException("Could not verify the configured Razorpay plan.");
        Object itemValue=details.get("item");
        if(!(itemValue instanceof Map<?,?> item)) throw new IllegalStateException("Razorpay plan has no item details.");
        long amount=item.get("amount") instanceof Number n?n.longValue():-1L;
        String currency=Objects.toString(item.get("currency"),"");
        long interval=details.get("interval") instanceof Number n?n.longValue():-1L;
        String period=Objects.toString(details.get("period"),"").toLowerCase(Locale.ROOT);
        long expected=expectedLegacyAmount(plan);
        if(expected<0) expected=PlanCatalog.get(plan).pricePaise();
        int months=PlanCatalog.get(plan).billingMonths();
        boolean frequency=months==1?period.equals("monthly")&&interval==1:
            months==12?period.equals("yearly")&&interval==1:
            months==3?((period.equals("quarterly")&&interval==1)||(period.equals("monthly")&&interval==3)):
            period.equals("monthly")&&interval==6;
        if(amount!=expected||!currency.equalsIgnoreCase("INR")||!frequency)
            throw new IllegalStateException("Configured Razorpay plan does not match the catalogue amount, currency and billing interval for "+plan+".");
    }
    private long expectedLegacyAmount(SubscriptionPlan p){return switch(p){
        case MONTHLY->14900L; case QUARTERLY->34900L; case HALF_YEAR->59900L;
        case ANNUAL->79900L; case STUDENT->39900L; default->-1L;};}

    public void cancelSubscription(String ref,boolean atCycleEnd) {
        if(ref==null||ref.isBlank()) return;
        if(keyId.isBlank()||keySecret.isBlank()) throw new IllegalStateException("Cannot cancel a provider subscription: Razorpay credentials are not configured.");
        try { client.post().uri("/subscriptions/{id}/cancel",ref).contentType(MediaType.APPLICATION_JSON)
            .body(Map.of("cancel_at_cycle_end",atCycleEnd?1:0)).retrieve().toBodilessEntity(); }
        catch(RestClientResponseException failure){
            Map<String,Object> current=client.get().uri("/subscriptions/{id}",ref).retrieve().body(new ParameterizedTypeReference<>(){});
            String status=current==null?"":Objects.toString(current.get("status"),"");
            if(!Set.of("cancelled","completed","expired").contains(status)) throw failure;
        }
    }
    public Map<String,Object> fetchSubscription(String ref) {
        if(ref==null||ref.isBlank()) throw new IllegalArgumentException("Missing provider subscription reference.");
        if(keyId.isBlank()||keySecret.isBlank()) throw new IllegalStateException("Razorpay credentials are not configured.");
        Map<String,Object> result=client.get().uri("/subscriptions/{id}",ref).retrieve().body(new ParameterizedTypeReference<>(){});
        if(result==null||result.get("id")==null) throw new IllegalStateException("Could not load subscription status from Razorpay.");
        return result;
    }

    public boolean hasCredentials() { return !keyId.isBlank() && !keySecret.isBlank(); }

    public Map<String,Boolean> planReadiness() {
        Map<String,Boolean> out=new LinkedHashMap<>();
        for(SubscriptionPlan plan : List.of(
            SubscriptionPlan.ESSENTIAL_MONTHLY, SubscriptionPlan.ESSENTIAL_ANNUAL,
            SubscriptionPlan.PLUS_MONTHLY, SubscriptionPlan.PLUS_ANNUAL,
            SubscriptionPlan.PRO_MONTHLY, SubscriptionPlan.PRO_ANNUAL,
            SubscriptionPlan.STUDENT_ESSENTIAL_ANNUAL)) {
            out.put(plan.name(), !planIds.getOrDefault(plan,"").isBlank());
        }
        return out;
    }

    public record Checkout(String subscriptionRef,String checkoutUrl,String planId) {}
}
