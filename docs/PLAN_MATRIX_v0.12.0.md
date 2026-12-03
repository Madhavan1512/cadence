# Proposed plan matrix — v0.12.0

**Status: proposal only; not approved for checkout.** Amounts are INR. The `BILLING_CHECKOUT_ENABLED` server switch defaults to `false`, and Razorpay plan IDs must be separately configured and verified against these amounts and intervals.

| SKU | Price | Workspaces | Browser profiles | Routines | Goals | Habits | Life Mix categories | Feature level |
|---|---:|---:|---:|---:|---:|---:|---:|---|
| Free Preview | ₹0 | 1 | 1 | 5 | 3 | 5 | 3 | One workspace, preview modules, basic insights, no Routine Lab |
| Essential Monthly | ₹249/month | 2 | 2 | 50 | 25 | 25 | 10 | Full modules, Routine Lab Balance and Focus |
| Essential Annual | ₹1,999/year | 3 | 3 | 100 | 40 | 50 | 15 | Essential features, all Routine Lab modes, annual capacity bonus |
| Plus Monthly | ₹399/month | 4 | 3 | 200 | 100 | 100 | 25 | Essential features plus seven-day advanced insights |
| Plus Annual | ₹3,199/year | 5 | 4 | 300 | 150 | 150 | 40 | Plus features, annual capacity bonus |
| Pro Monthly | ₹699/month | 8 | 4 | 500 | 250 | 250 | 60 | Plus features plus cross-workspace aggregate insights |
| Pro Annual | ₹5,599/year | 10 | 5 | 1,000 | 500 | 500 | 100 | Pro features, highest capacity allowance |
| Student Annual | ₹1,499/year | 3 | 3 | 100 | 40 | 50 | 15 | Essential Annual level for verified adult higher-education students; disabled pending provider integration |

## Product rules

- All paid plans have the same AI model-choice policy. AI selection is based on the customer's device capability and explicit choice, never hidden behind a subscription tier.
- Monthly and annual variants have different limits; annual is a higher-capacity commitment, not just the same service for longer.
- Free is a useful preview rather than a competing unlimited alternative. Existing data is never deleted on downgrade; export remains available.
- Device limits count trusted browser profiles controlled by first-party cookies and server sessions. They do not claim to identify physical devices and do not use invasive fingerprinting.
- Annual values are proposal capacity bonuses; validate support load, storage, database costs and retention before activation.
- No extra paid tier or AI model tier should be created without owner approval.

## Upgrade path

- Free → Essential.
- Essential → Plus.
- Plus → Pro.
- Monthly → Annual can be offered through a new provider authorisation or at renewal, subject to provider/payment-method support. Do not promise universal instant proration.

## Commercial checks before launch

1. Confirm the exact list prices, taxes and renewal disclosure.
2. Create a corresponding Razorpay test plan for every enabled SKU.
3. Verify amount, INR currency and billing interval through provider API before creating checkout.
4. Test 30-day trial, no-second-trial, first charge, payment failure, cancellation, refund, webhook replay, grace period and downgrade.
5. Validate willingness to pay and cost-to-serve for each tier.
6. Enable `BILLING_CHECKOUT_ENABLED` only after an owner-approved release checklist and sandbox evidence exist.
