package com.cadence.app.subscriptions;
import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;
@Entity @Table(name="subscription")
public class SubscriptionRecord {
    @Id @GeneratedValue(strategy=GenerationType.UUID) private UUID id;
    @Column(name="user_id", nullable=false) private UUID userId;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=30) private SubscriptionPlan plan;
    @Enumerated(EnumType.STRING) @Column(nullable=false, length=24) private SubscriptionStatus status;
    @Column(name="trial_started_at") private Instant trialStartedAt;
    @Column(name="trial_ends_at") private Instant trialEndsAt;
    @Column(name="trial_used_at") private Instant trialUsedAt;
    @Column(name="export_grace_ends_at") private Instant exportGraceEndsAt;
    @Column(name="current_period_ends_at") private Instant currentPeriodEndsAt;
    @Column(name="payment_provider") private String paymentProvider;
    @Column(name="provider_customer_ref") private String providerCustomerRef;
    @Column(name="provider_subscription_ref") private String providerSubscriptionRef;
    @Column(name="provider_checkout_url") private String providerCheckoutUrl;
    @Column(name="provider_checkout_created_at") private Instant providerCheckoutCreatedAt;
    @Column(name="provider_plan_ref") private String providerPlanRef;
    @Column(name="quoted_amount_minor") private Long quotedAmountMinor;
    @Column(name="quoted_currency", length=3) private String quotedCurrency;
    @Column(name="payment_method_token_ref") private String paymentMethodTokenRef;
    @Column(name="cancel_at_period_end", nullable=false) private boolean cancelAtPeriodEnd;
    @Column(name="created_at", nullable=false) private Instant createdAt=Instant.now();
    @Column(name="updated_at", nullable=false) private Instant updatedAt=Instant.now();
    protected SubscriptionRecord() {}
    public SubscriptionRecord(UUID userId, SubscriptionPlan plan, SubscriptionStatus status) { this.userId=userId; this.plan=plan; this.status=status; }
    @PreUpdate void touch(){ updatedAt=Instant.now(); }
    public UUID getId(){return id;} public UUID getUserId(){return userId;} public SubscriptionPlan getPlan(){return plan;} public void setPlan(SubscriptionPlan value){plan=value;}
    public SubscriptionStatus getStatus(){return status;} public void setStatus(SubscriptionStatus s){status=s;}
    public Instant getTrialStartedAt(){return trialStartedAt;} public void setTrialStartedAt(Instant v){trialStartedAt=v;}
    public Instant getTrialEndsAt(){return trialEndsAt;} public void setTrialEndsAt(Instant v){trialEndsAt=v;}
    public Instant getTrialUsedAt(){return trialUsedAt;} public void setTrialUsedAt(Instant v){trialUsedAt=v;}
    public Instant getExportGraceEndsAt(){return exportGraceEndsAt;} public void setExportGraceEndsAt(Instant v){exportGraceEndsAt=v;}
    public Instant getCurrentPeriodEndsAt(){return currentPeriodEndsAt;} public void setCurrentPeriodEndsAt(Instant v){currentPeriodEndsAt=v;}
    public String getPaymentProvider(){return paymentProvider;} public void setPaymentProvider(String v){paymentProvider=v;}
    public String getProviderSubscriptionRef(){return providerSubscriptionRef;} public void setProviderSubscriptionRef(String v){providerSubscriptionRef=v;}
    public String getProviderCheckoutUrl(){return providerCheckoutUrl;} public void setProviderCheckoutUrl(String v){providerCheckoutUrl=v;}
    public Instant getProviderCheckoutCreatedAt(){return providerCheckoutCreatedAt;} public void setProviderCheckoutCreatedAt(Instant v){providerCheckoutCreatedAt=v;}
    public boolean isCancelAtPeriodEnd(){return cancelAtPeriodEnd;} public void setCancelAtPeriodEnd(boolean v){cancelAtPeriodEnd=v;}
    public String getProviderPlanRef(){return providerPlanRef;} public void setProviderPlanRef(String v){providerPlanRef=v;}
    public Long getQuotedAmountMinor(){return quotedAmountMinor;} public void setQuotedAmountMinor(Long v){quotedAmountMinor=v;}
    public String getQuotedCurrency(){return quotedCurrency;} public void setQuotedCurrency(String v){quotedCurrency=v;}
    public Instant getCreatedAt(){return createdAt;}
    public void markFree(){ plan=SubscriptionPlan.FREE; status=SubscriptionStatus.FREE; cancelAtPeriodEnd=false; paymentProvider=null; providerCustomerRef=null; providerSubscriptionRef=null; providerCheckoutUrl=null; providerCheckoutCreatedAt=null; providerPlanRef=null; quotedAmountMinor=null; quotedCurrency=null; paymentMethodTokenRef=null; trialStartedAt=null; trialEndsAt=null; exportGraceEndsAt=null; currentPeriodEndsAt=null; }
}
