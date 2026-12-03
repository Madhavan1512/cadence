# Release review — v0.12.0

## Product decisions recorded

- Premium brand personality selected; no final name has cleared an initial public-web collision screen plus formal trademark/domain clearance. `Cadence` remains an internal codename. Public SEO stays neutral and noindex.
- Student plan is restricted to verified, currently enrolled higher-education students aged 18+. Provider initiation/callback is not implemented; the offer remains disabled.
- Free limits confirmed: one workspace, one trusted browser profile.
- Paid products are differentiated by feature tier and capacity: Essential, Plus and Pro; each has Monthly and Annual variants with distinct caps. Student Annual is separately gated.
- AI model selection is hardware-led and independent of price tier. Runtime/model credits remain visible.
- Navigation remains hybrid and frontend modular HTML/CSS/JavaScript; backend Spring Boot + PostgreSQL.

## Commercial safety change

A new `BILLING_CHECKOUT_ENABLED` switch defaults to `false` in `application.yml` and `.env.example`. The checkout endpoint returns HTTP 503 while it is false. Setting Razorpay credentials or plan IDs alone cannot enable checkout. Cancellation and account data export remain available to authenticated customers. This protects against accidentally enabling unapproved proposed prices.

## Checks completed in this environment

- 16/16 Node planner/workspace tests pass.
- JavaScript syntax checks pass for frontend assets and Cloudflare Worker.
- Python syntax checks pass for scripts.
- Frontend structure (21 files) and local link checks pass.
- Backend source-contract checks pass, including plan gates, legacy route limits, cross-workspace aggregate endpoints, and checkout disabled-by-default assertions.
- Plan catalogue consistency passes: 8 products and matching prices/caps across JSON, Java, registration and pricing display.
- JDK 21 isolated compile/run test passes for `PlanCatalog`, `PlanEntitlements` and subscription lifecycle classes. `scripts/check_plan_java.sh` was added to CI.
- YAML, JSON, POM XML, version and migration ordering checks pass.
- ZIP archive will be validated after packaging.

## Not verified here

- Full Spring Boot/Maven compilation and application startup: Maven is unavailable in this environment and Maven Central/Apache downloads are unreachable from this container.
- PostgreSQL/Flyway integration: Docker/PostgreSQL unavailable locally; CI job is configured but has not been run on GitHub.
- Playwright browser E2E: configured in CI, but local Chromium navigation to the local server is blocked by the environment (`ERR_BLOCKED_BY_ADMINISTRATOR`).
- Live/test Razorpay, transactional email provider, student identity verification provider, AI device benchmarks and production hosting: not connected.

## Production blockers

1. Run a green GitHub Actions workflow including Maven, PostgreSQL and Playwright.
2. Complete admin/support MFA and independent penetration/security assessment; enforce CSP only after report-only findings are resolved.
3. Approve name, mark, domain, public operator/legal documents and privacy/data-protection review.
4. Verify production email delivery, SPF, DKIM and DMARC.
5. Approve the pricing/cap matrix; configure Razorpay test plans; prove trial/renewal/cancellation/refund/webhook/reconciliation flows. Checkout is hard-disabled by default.
6. Complete SheerID/DigiLocker provider contract, adult-age proof, current-enrolment evidence, consent, callbacks and expiry tests. Keep student checkout disabled until then.
7. Benchmark AI models on representative desktop/mobile hardware; verify model/runtime licences, attribution, download integrity and model-cache deletion behaviour.
8. Provision production backend and managed PostgreSQL with TLS, encrypted backups, restore drill, monitoring, incident response and rollback.
9. Run accessibility, browser matrix, load and data migration tests before public paid registration.

## Name decision

No candidate is promoted in this version. Recent screening identified existing product/company/trademark uses for the names previously explored. Further names must be checked for exact and phonetic overlaps in relevant software/SaaS trademark classes, app stores, company registries, search results and registrar availability before any public use.
