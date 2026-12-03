# India-first launch policy — v0.13.0

## Market sequence

1. India-first launch, with displayed prices and billing in INR.
2. Razorpay is the initial payment-gateway integration, subject to merchant approval and full recurring-payment sandbox validation.
3. Add international regions only after India operations, customer support, taxes, privacy and payment reconciliation are stable. International payment gateways, currencies, tax and student-verification providers must be evaluated by market rather than assumed to work globally.

## Payment security

- Never collect bank account logins, OTPs, PINs or card details in Cadence forms or chat. Owner settlement details are entered only into the payment provider's secured merchant onboarding flow.
- Use provider-hosted payment authorisation, verify payment webhooks server-side, enforce signature verification and idempotency, reconcile provider subscription state and never unlock access based on a browser redirect alone.
- Preserve `BILLING_CHECKOUT_ENABLED=false` until all test SKUs, trial expiry, first charge, failed payment, cancellation, refund, webhook replay and settlement reconciliation checks pass.
- The trial is 30 days after payment-method authorisation. Clearly show selected tier, renewal date, recurring amount and cancellation instructions before consent.
- At expiry without confirmed payment, grant the agreed 24-hour data export window; then move to restricted Free without deleting user data.

## Student eligibility

- Launch student pricing only for people aged 18 or older who are currently enrolled in higher education.
- Institutional email is a weak signal, not proof by itself.
- SheerID can be the preferred provider for markets and higher-education segments expressly supported in our contract and configuration.
- DigiLocker/NAD can provide academic-award evidence where records are present and the student has consented; an academic award alone does not prove current enrolment. A separate current-enrolment source or verifier approval is required.
- Do not upload/store more identity material than necessary. Store provider decision, eligibility category, verified-at/expiry timestamps, consent record and minimal audit reference; delete raw verification documents according to the contracted retention policy.
- Student checkout remains disabled until the provider, current-enrolment evidence, adult age gate, consent and renewal re-verification lifecycle are tested.

## Public SEO readiness

- Continue `noindex,nofollow` while public name, legal operator and canonical hostname are not approved.
- After approval, generate canonical URLs, sitemap, robots directives, OpenGraph metadata and Search Console property for the actual production hostname.
- Prioritise original pages with user value: routine planner, habit tracker, goal planner, weekly time budgeting and personal productivity workspace. Avoid thin doorway pages and keyword stuffing.
