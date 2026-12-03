# Subscription lifecycle

1. Registration creates a CUSTOMER account and a PENDING_SETUP subscription for the selected paid plan (or FREE for the free plan). Email verification is required before login.
2. The first paid-plan checkout creates a Razorpay subscription using the configured plan ID and a future billing start date exactly 30 days ahead. The provider hosts payment-method authorisation. A persistent `trial_used_at` flag prevents the same account receiving another free trial after downgrade/cancellation.
3. The application does not grant the first trial until the `subscription.authenticated` webhook has a valid HMAC signature and is processed idempotently. A returning customer whose `trial_used_at` is already set gets an immediate-start provider subscription without a second free period; paid features remain locked until `subscription.activated` or `subscription.charged` confirms activation.
4. At trial end, the scheduler moves TRIALING to EXPORT_GRACE and sets a 24-hour end time. The customer workspace displays a prominent export warning and one-click full-data export. The provider is expected to start the recurring billing cycle on the scheduled date.
5. `subscription.activated` or `subscription.charged` moves the account to ACTIVE. `subscription.halted`, `subscription.pending`, `subscription.paused` or `payment.failed` moves to PAST_DUE with a 24-hour export grace. `subscription.resumed` restores ACTIVE when confirmed by the provider.
6. After grace expiry, the scheduler requests immediate provider cancellation, then changes the subscription to FREE only after cancellation succeeds. If provider cancellation fails, the account remains in export grace and the worker retries; monitor failures and reconcile provider state.
7. Data export remains available on FREE and after cancellation; data is not deleted by a downgrade. Users above a Free-plan cap can continue editing/deleting existing records but cannot increase the record count until upgrading.
8. A customer may select a paid plan during the 24-hour export grace. The old provider subscription is cancelled before a replacement is created to avoid duplicate recurring mandates. If provider cancellation fails, the replacement checkout is not created.

## Notes
- Provider event types and payload shapes must be confirmed against the merchant dashboard's webhook configuration and tested using Razorpay test mode before production.
- The initial implementation has webhook idempotency via `(provider, provider_event_id)` and HMAC verification. If a subscription lifecycle event arrives before its local checkout row is committed, the endpoint returns `503` without recording it so the provider can retry. This retry behaviour still requires integration tests with real sandbox webhook samples.
- `trial_used_at` is backfilled from previous `trial_started_at` / `trial_ends_at` values in Flyway V7. Do not clear this field when marking an account Free.
- The daily billing lifecycle depends on a continuously running Spring Boot process. Production must run at least one scheduler instance and monitor missed job execution.
- Plan IDs are merchant-specific and must be created in Razorpay Dashboard, then supplied as environment secrets/configuration.
- Trial authorization setup is a separate flow from recurring charges. The app must disclose the plan price, renewal date, cancellation method and any authorization charge shown by the provider.
