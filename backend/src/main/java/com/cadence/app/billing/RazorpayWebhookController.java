package com.cadence.app.billing;

import com.cadence.app.subscriptions.*;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/webhooks/razorpay")
public class RazorpayWebhookController {
    private final String secret; private final ObjectMapper mapper; private final JdbcTemplate jdbc; private final SubscriptionRepository subscriptions;
    public RazorpayWebhookController(@Value("${app.razorpay.webhook-secret:}") String secret, ObjectMapper mapper, JdbcTemplate jdbc, SubscriptionRepository subscriptions) {
        this.secret=secret; this.mapper=mapper; this.jdbc=jdbc; this.subscriptions=subscriptions;
    }
    @PostMapping @Transactional
    public ResponseEntity<?> receive(@RequestBody String raw,
        @RequestHeader(value="X-Razorpay-Signature", required=false) String signature,
        @RequestHeader(value="X-Razorpay-Event-Id", required=false) String eventId) {
        if (raw == null || raw.length() > 1_000_000) return ResponseEntity.status(413).build();
        if (secret.isBlank() || signature==null || eventId==null || eventId.isBlank()) return ResponseEntity.status(401).build();
        if (!constantTimeEquals(hmac(raw), signature)) return ResponseEntity.status(401).build();
        final JsonNode root;
        try { root=mapper.readTree(raw); }
        catch (Exception invalid) { return ResponseEntity.badRequest().body("Invalid webhook payload"); }
        if (!process(root,eventId)) return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build();
        return ResponseEntity.ok().build();
    }
    protected boolean process(JsonNode root, String eventId) {
        String event=root.path("event").asText("unknown");
        if (event.startsWith("refund.") || event.startsWith("payment.dispute.")) {
            return processAdjustment(root, event, eventId);
        }
        // Ignore unrelated events, but ask the provider to retry lifecycle events
        // whose subscription row is not committed yet (a checkout/webhook race).
        if (!event.startsWith("subscription.") && !"payment.failed".equals(event)) return true;
        String ref=root.path("payload").path("subscription").path("entity").path("id").asText("");
        JsonNode payment=root.path("payload").path("payment").path("entity");
        if (ref.isBlank()) ref=payment.path("subscription_id").asText("");
        if (ref.isBlank()) return false;
        SubscriptionRecord sub=subscriptions.findByProviderSubscriptionRef(ref).orElse(null);
        if (sub==null) return false;
        Long amount=payment.path("amount").canConvertToLong()?payment.path("amount").asLong():null;
        String currency=payment.path("currency").asText(""); if(currency.length()!=3) currency=null;
        int inserted=jdbc.update("insert into payment_event(provider,provider_event_id,user_id,subscription_id,event_type,amount_minor,currency,verified_at,processed_at,payload_redacted) values ('RAZORPAY',?,?,?,?,?,?,now(),now(),jsonb_build_object('event',?)) on conflict(provider,provider_event_id) do nothing",
            eventId, sub==null?null:sub.getUserId(), sub==null?null:sub.getId(), event, "subscription.charged".equals(event)?amount:null, "subscription.charged".equals(event)?currency:null, event);
        if (inserted==0) return true;
        Instant now=Instant.now();
        switch(event) {
            case "subscription.authenticated" -> {
                // A deferred start date denotes the one-time trial. A returning customer
                // with no trial window stays pending until the provider confirms activation/charge.
                if (sub.getTrialStartedAt()!=null && sub.getTrialEndsAt()!=null) {
                    if (sub.getStatus()==SubscriptionStatus.PENDING_SETUP) sub.setStatus(SubscriptionStatus.TRIALING);
                    if (sub.getTrialUsedAt()==null) sub.setTrialUsedAt(now);
                    sub.setProviderCheckoutCreatedAt(null);
                    Instant providerTrialEnd = providerCurrentEnd(root);
                    if (providerTrialEnd != null && providerTrialEnd.isAfter(now)) sub.setCurrentPeriodEndsAt(providerTrialEnd);
                    else sub.setCurrentPeriodEndsAt(sub.getTrialEndsAt());
                }
            }
            case "subscription.activated","subscription.charged" -> {
                sub.setStatus(SubscriptionStatus.ACTIVE);
                sub.setProviderCheckoutCreatedAt(null);
                if (sub.getTrialStartedAt()!=null && sub.getTrialUsedAt()==null) sub.setTrialUsedAt(sub.getTrialStartedAt());
                Instant providerPeriodEnd = providerCurrentEnd(root);
                sub.setCurrentPeriodEndsAt(providerPeriodEnd != null && providerPeriodEnd.isAfter(now) ? providerPeriodEnd : nextPeriod(sub, now));
                sub.setExportGraceEndsAt(null); sub.setCancelAtPeriodEnd(false);
            }
            case "subscription.halted","subscription.pending","subscription.paused","payment.failed" -> {
                sub.setStatus(SubscriptionStatus.PAST_DUE); sub.setExportGraceEndsAt(now.plus(SubscriptionLifecycle.EXPORT_GRACE));
            }
            case "subscription.resumed" -> {
                sub.setStatus(SubscriptionStatus.ACTIVE);
                Instant providerPeriodEnd = providerCurrentEnd(root);
                if (providerPeriodEnd != null && providerPeriodEnd.isAfter(now)) sub.setCurrentPeriodEndsAt(providerPeriodEnd);
                sub.setExportGraceEndsAt(null); sub.setCancelAtPeriodEnd(false);
            }
            case "subscription.cancelled","subscription.completed" -> {
                Instant providerEnd = providerCurrentEnd(root);
                if (providerEnd != null) sub.setCurrentPeriodEndsAt(providerEnd);
                if (sub.getCurrentPeriodEndsAt()!=null && sub.getCurrentPeriodEndsAt().isAfter(now)) sub.setCancelAtPeriodEnd(true);
                else { sub.setStatus(SubscriptionStatus.EXPORT_GRACE); sub.setExportGraceEndsAt(now.plus(SubscriptionLifecycle.EXPORT_GRACE)); sub.setProviderSubscriptionRef(null); sub.setProviderCheckoutUrl(null); sub.setProviderCheckoutCreatedAt(null); }
            }
            default -> { }
        }
        return true;
    }
    private boolean processAdjustment(JsonNode root, String event, String eventId) {
        JsonNode payment = root.path("payload").path("payment").path("entity");
        JsonNode refund = root.path("payload").path("refund").path("entity");
        JsonNode dispute = root.path("payload").path("dispute").path("entity");
        String ref = payment.path("subscription_id").asText("");
        SubscriptionRecord sub = ref.isBlank() ? null : subscriptions.findByProviderSubscriptionRef(ref).orElse(null);
        if (sub == null) {
            String userIdText = payment.path("notes").path("cadence_user_id").asText("");
            if (userIdText.isBlank()) userIdText = refund.path("notes").path("cadence_user_id").asText("");
            if (!userIdText.isBlank()) {
                try { sub = subscriptions.findFirstByUserIdOrderByCreatedAtDesc(java.util.UUID.fromString(userIdText)).orElse(null); }
                catch (IllegalArgumentException ignored) { }
            }
        }
        JsonNode amountNode = event.startsWith("refund.") ? refund.path("amount") : dispute.path("amount");
        Long amount = amountNode.canConvertToLong() ? amountNode.asLong() : null;
        String currency = (event.startsWith("refund.") ? refund : dispute).path("currency").asText("");
        if (currency.length() != 3) currency = payment.path("currency").asText("");
        if (currency.length() != 3) currency = null;
        int inserted = jdbc.update(
            "insert into payment_event(provider,provider_event_id,user_id,subscription_id,event_type,amount_minor,currency,verified_at,processed_at,payload_redacted) values ('RAZORPAY',?,?,?,?,?,?,now(),now(),jsonb_build_object('event',?)) on conflict(provider,provider_event_id) do nothing",
            eventId, sub == null ? null : sub.getUserId(), sub == null ? null : sub.getId(), event, amount, currency, event);
        if (inserted == 0) return true;
        if (sub != null && "payment.dispute.lost".equals(event) && SubscriptionLifecycle.canUsePaidFeatures(sub.getStatus())) {
            Instant now = Instant.now();
            sub.setStatus(SubscriptionStatus.EXPORT_GRACE);
            sub.setExportGraceEndsAt(now.plus(SubscriptionLifecycle.EXPORT_GRACE));
        }
        if (sub != null) {
            jdbc.update("insert into audit_event(actor_user_id,action,target_type,target_id,metadata_redacted) values (null,?,'SUBSCRIPTION',?,jsonb_build_object('eventId',?))",
                "PAYMENT_" + event.replace('.', '_').toUpperCase(java.util.Locale.ROOT), sub.getId().toString(), eventId);
        }
        return true;
    }
    private Instant providerCurrentEnd(JsonNode root) {
        JsonNode entity = root.path("payload").path("subscription").path("entity");
        JsonNode currentEnd = entity.path("current_end");
        if (currentEnd.canConvertToLong() && currentEnd.asLong() > 0) return Instant.ofEpochSecond(currentEnd.asLong());
        return null;
    }
    private Instant nextPeriod(SubscriptionRecord s,Instant now){
        int months=PlanCatalog.get(s.getPlan()).billingMonths();
        return months<=0?now:now.atZone(java.time.ZoneOffset.UTC).plusMonths(months).toInstant();
    }
    private String hmac(String raw){try{Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8),"HmacSHA256"));return HexFormat.of().formatHex(mac.doFinal(raw.getBytes(StandardCharsets.UTF_8)));}catch(Exception e){throw new IllegalStateException(e);}}
    private boolean constantTimeEquals(String expected,String actual){try{return MessageDigest.isEqual(expected.getBytes(StandardCharsets.US_ASCII),actual.toLowerCase(java.util.Locale.ROOT).getBytes(StandardCharsets.US_ASCII));}catch(Exception e){return false;}}
}
