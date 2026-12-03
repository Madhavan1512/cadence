# Release review — v0.11.0

## Current decision state

- Premium brand personality selected; public name still pending trademark/domain clearance. The marketing site remains neutral and noindex.
- Adult (18+) higher-education student eligibility selected; student checkout must remain disabled until a provider proves current enrolment, age and consent under an approved programme.
- Free caps selected: one workspace and one active trusted browser profile.
- Paid capacity is tiered: Essential, Plus and Pro, each with monthly and annual products. Annual products have higher caps than monthly products. The revised premium-positioning price catalogue remains proposed and requires owner approval before provider plans are created.
- AI model choice is hardware-led and independent of price tier.

## Proposed premium pricing

| Product | Proposed INR price | Workspaces | Browser profiles | Routines | Goals | Habits | Life Mix categories |
|---|---:|---:|---:|---:|---:|---:|---:|
| Free Preview | ₹0 | 1 | 1 | 5 | 3 | 5 | 3 |
| Essential Monthly | ₹249/month | 2 | 2 | 50 | 25 | 25 | 10 |
| Essential Annual | ₹1,999/year | 3 | 3 | 100 | 40 | 50 | 15 |
| Plus Monthly | ₹399/month | 4 | 3 | 200 | 100 | 100 | 25 |
| Plus Annual | ₹3,199/year | 5 | 4 | 300 | 150 | 150 | 40 |
| Pro Monthly | ₹699/month | 8 | 4 | 500 | 250 | 250 | 60 |
| Pro Annual | ₹5,599/year | 10 | 5 | 1,000 | 500 | 500 | 100 |
| Student Annual | ₹1,499/year | 3 | 3 | 100 | 40 | 50 | 15 |

These values are test catalogue proposals only. Razorpay checkout must remain disabled until they are approved, matching test-mode plans are created and the user-facing cancellation/trial disclosures have been reviewed.

## Additional entitlement/security pass

- The legacy `/api/workspace` write and import routes now enforce the same plan caps and specialist-module gates as `/api/workspaces/{workspaceId}/...`.
- Routine Lab schedule overrides carry their scenario mode; the server validates it against the selected plan.
- Pro cross-workspace insights are returned by a Pro-gated endpoint as aggregate counts only.

## Checks run

- Node planner/workspace tests: 16 passed.
- Frontend JS syntax, structure and HTML link checks: passed.
- Backend static contract checks: passed after fixing numeric Flyway migration sorting.
- YAML, JSON and Maven POM XML parsing: passed.
- Full Maven compile, PostgreSQL integration, and Playwright browser E2E: not run successfully in this environment. Maven/Docker are unavailable and local Chromium server access is blocked. GitHub Actions has not yet run because the source has not been pushed to a repository.

## Critical release blockers

1. Full CI green (Maven, PostgreSQL, browser E2E).
2. Independent security review, tenant isolation, admin/support MFA, enforced CSP and load testing.
3. Final brand/domain, operating entity and approved legal/privacy/tax disclosures.
4. Real mail delivery and domain authentication.
5. Razorpay merchant approval and method-specific trial/renewal/failed-payment/cancel/refund/upgrade tests.
6. SheerID/DigiLocker approval, consent flow and current enrolment evidence.
7. Local AI model benchmark and third-party notices.
8. Production hosting, TLS, backups/restore, monitoring, incident response and rollback.

## Payment method caveat

Razorpay plan changes are not universal. Its current public materials describe proration/updating for eligible card subscription flows, while UPI AutoPay and eMandate do not support the same in-place update flow. Until tested against the merchant account and payment method, active users should cancel at period end and re-authorise a different plan rather than promising immediate upgrade. [Razorpay subscription guide](https://razorpay.com/blog/best-payment-gateway-pricing-saas-india-tco-guide/)
