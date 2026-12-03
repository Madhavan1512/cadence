# v0.11.0 — Tiered commercial catalogue and verification gates

## Added
- Proposed Essential, Plus and Pro tiers, each with monthly and annual SKUs and different caps. Raised the proposed premium-positioning prices to ₹249/₹1,999 Essential, ₹399/₹3,199 Plus, and ₹699/₹5,599 Pro; verified Student Annual proposed at ₹1,499.
- Annual variants have higher caps than their monthly counterpart; tier feature gates are enforced by backend entitlements.
- AI model choice remains independent of subscription tier and is hardware-led.
- Customer-only billing and student-verification endpoints; student discount requires consent, adult verification, current enrolment verification and an unexpired provider result.
- Student pricing is visibly disabled until approved provider initiation/callback integration is complete.
- Tier-aware upgrade suggestions: Free → Essential, Essential → Plus, Plus → Pro.
- PostgreSQL advisory lock for the subscription sweep and account-row locks for billing/workspace quota mutations.
- Premium design direction recorded; brand remains provisional and public identity neutral pending trademark/domain review.

- Closed a legacy default-workspace API quota bypass by applying the same server-side plan caps and specialist-module gates as the multi-workspace API.
- Enforced each SKU's allowed Routine Lab modes on changed schedule overrides.
- Added a Pro-only cross-workspace aggregate endpoint; it returns per-workspace counts rather than raw records.

## Important limitations
- Prices and caps are proposals, not activated offers. Razorpay plan IDs and live merchant onboarding are not configured.
- No SheerID or DigiLocker provider API/callback is implemented; the student status endpoint is read-only and offers remain closed.
- Current-plan changes for an already active subscription are not automated. Provider/payment-method capabilities must be handled before offering in-place upgrades or prorations.
- Full Maven/Spring/PostgreSQL runtime tests and external security review remain launch blockers.

## Verification updates
- Corrected Flyway migration-order validator to sort numeric versions (V1…V10), not lexicographically.
- Added a front-end/Java/JSON pricing consistency gate.
- Full Maven, PostgreSQL, and browser runtime validation remain external/CI gates.
