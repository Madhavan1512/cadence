package com.cadence.app.billing;

import static org.junit.jupiter.api.Assertions.*;

import com.cadence.app.subscriptions.SubscriptionPlan;
import com.cadence.app.subscriptions.SubscriptionRecord;
import com.cadence.app.subscriptions.SubscriptionRepository;
import com.cadence.app.subscriptions.SubscriptionStatus;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    properties = "app.razorpay.webhook-secret=test-webhook-secret-at-least-32-chars"
)
class RazorpayWebhookControllerTest {
    private static final String SECRET = "test-webhook-secret-at-least-32-chars";

    @Autowired RazorpayWebhookController controller;
    @Autowired SubscriptionRepository subscriptions;
    @Autowired JdbcTemplate jdbc;
    @Autowired ObjectMapper mapper;

    @Test
    @Transactional
    void rejectsInvalidSignatureAndHandlesTrialChargeRefundDisputeIdempotently() throws Exception {
        UUID userId = UUID.randomUUID();
        String email = "webhook-" + userId + "@example.test";
        jdbc.update(
            "insert into app_user(id,email,email_normalized,display_name,password_hash,email_verified_at) values (?,?,?,?,?,now())",
            userId, email, email, "Webhook Test", "not-a-login-password"
        );
        SubscriptionRecord sub = new SubscriptionRecord(userId, SubscriptionPlan.ESSENTIAL_MONTHLY, SubscriptionStatus.PENDING_SETUP);
        sub.setProviderSubscriptionRef("sub_test_" + userId.toString().substring(0, 8));
        sub.setTrialStartedAt(Instant.now());
        sub.setTrialEndsAt(Instant.now().plusSeconds(30L * 86400));
        subscriptions.saveAndFlush(sub);

        String chargedPayload = """
            {"event":"subscription.charged","payload":{"subscription":{"entity":{"id":"%s","current_end":%d}},"payment":{"entity":{"amount":24900,"currency":"INR","subscription_id":"%s"}}}}
            """.formatted(sub.getProviderSubscriptionRef(), Instant.now().plusSeconds(30L * 86400).getEpochSecond(), sub.getProviderSubscriptionRef());

        var badSig = controller.receive(chargedPayload, "deadbeef", "evt_bad_1");
        assertEquals(HttpStatus.UNAUTHORIZED, badSig.getStatusCode());

        var okCharge = controller.receive(chargedPayload, hmac(chargedPayload), "evt_charge_1");
        assertEquals(HttpStatus.OK, okCharge.getStatusCode());
        assertEquals(SubscriptionStatus.ACTIVE, subscriptions.findById(sub.getId()).orElseThrow().getStatus());

        // Duplicate event id does not create a second payment_event row.
        var dupCharge = controller.receive(chargedPayload, hmac(chargedPayload), "evt_charge_1");
        assertEquals(HttpStatus.OK, dupCharge.getStatusCode());
        Integer chargeCount = jdbc.queryForObject("select count(*) from payment_event where provider_event_id='evt_charge_1'", Integer.class);
        assertEquals(1, chargeCount);

        String refundPayload = """
            {"event":"refund.processed","payload":{"refund":{"entity":{"amount":24900,"currency":"INR"}},"payment":{"entity":{"subscription_id":"%s","currency":"INR"}}}}
            """.formatted(sub.getProviderSubscriptionRef());
        var refundResp = controller.receive(refundPayload, hmac(refundPayload), "evt_refund_1");
        assertEquals(HttpStatus.OK, refundResp.getStatusCode());
        Integer refundRows = jdbc.queryForObject("select count(*) from payment_event where provider_event_id='evt_refund_1' and event_type='refund.processed'", Integer.class);
        assertEquals(1, refundRows);

        String disputeLostPayload = """
            {"event":"payment.dispute.lost","payload":{"dispute":{"entity":{"amount":24900,"currency":"INR"}},"payment":{"entity":{"subscription_id":"%s","currency":"INR"}}}}
            """.formatted(sub.getProviderSubscriptionRef());
        var disputeResp = controller.receive(disputeLostPayload, hmac(disputeLostPayload), "evt_dispute_lost_1");
        assertEquals(HttpStatus.OK, disputeResp.getStatusCode());
        assertEquals(SubscriptionStatus.EXPORT_GRACE, subscriptions.findById(sub.getId()).orElseThrow().getStatus());
    }

    private static String hmac(String raw) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return HexFormat.of().formatHex(mac.doFinal(raw.getBytes(StandardCharsets.UTF_8)));
    }
}
