# v0.12.0 — Commercial and security release gate

## Added
- Hard-disabled checkout by default; the server requires explicit `BILLING_CHECKOUT_ENABLED=true` after owner approval and payment-provider sandbox release gates.
- Explicit `BILLING_CHECKOUT_ENABLED=false` guard. Proposed prices cannot be charged merely because Razorpay credentials or plan IDs are present.
- Java 21 no-Maven smoke test for the plan catalogue and entitlements, included in GitHub Actions.
- Detailed plan matrix and security release gate.
- Updated release review covering monthly/annual differentiated caps, paid feature tiers, adult student-verification restrictions, and disabled-by-default checkout.

## Retained from v0.11.0
- Essential, Plus and Pro tiers; monthly and annual SKUs with distinct capacity and feature entitlements.
- Free preview, 30-day payment-method authorised trial, 24-hour export grace, downgrade while retaining user data.
- Account-scoped workspaces, tier-aware quotas, specialist modules and Routine Lab mode gates, Plus advanced insights and Pro cross-workspace aggregate insights.
- Hardware-led on-device AI model choice; no paid hosted inference tokens.
- Hybrid navigation and modular HTML/CSS/JavaScript frontend.

## Verification
- 16 Node tests; JS/Python syntax; front-end structure/link checks; backend contract checks; catalogue consistency; POM/YAML/JSON/version/migration checks; JDK 21 isolated plan-entitlement smoke all pass.
- Full Maven/Spring and PostgreSQL integration tests remain unverified in this environment; GitHub CI run still required.
