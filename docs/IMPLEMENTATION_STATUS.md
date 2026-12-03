# Implementation status — v0.16.0

## Implemented in source (not production-verified)

- Session-based authentication foundations: registration, login/logout, email verification/resend, password recovery, CSRF, password hashing and JDBC-backed sessions.
- Customer, Support and Administrator roles with API authorization; support-ticket assignment; administrator reporting and audit foundations.
- Account-scoped multi-workspace storage, JSON schema validation, import/export, account export and server-side plan quotas.
- Subscription lifecycle foundations: one-time 30-day trial after payment-method authorization, 24-hour export grace, restricted-Free downgrade with data retention, webhook signature/idempotency checks and Razorpay plan validation.
- Tiered commercial catalogue: Essential, Plus and Pro with monthly/annual SKUs; annual caps are higher than the matching monthly SKU. Catalogue prices remain proposed. Checkout is additionally guarded by `BILLING_CHECKOUT_ENABLED=false` by default, so setting gateway secrets alone cannot enable charges.
- Free Preview: 1 workspace, 1 trusted browser profile, capped planner items, specialist-module preview, no Routine Lab, basic insights, export and device-compatible local AI model choice.
- Paid entitlement differentiation: Essential unlocks all modules and selected Routine Lab modes; Plus adds advanced insights; Pro adds server-gated cross-workspace aggregate insights. Each annual SKU has higher capacity than its monthly SKU.
- Server-side quota enforcement is applied to both the multi-workspace API and the legacy default-workspace compatibility API. Routine Lab scenario mode is carried with each schedule override and checked against the selected SKU.
- Pro cross-workspace insights return aggregate counts from the user's own workspaces and do not return raw routine, goal or habit records. Non-Pro requests receive a payment-required response.
- Adult (18+) current higher-education student verification gates exist; Student Annual checkout remains disabled until approved provider integration, consent, age and current-enrolment evidence are present.
- Modular HTML/CSS/JavaScript frontend, public/authentication/customer/support/admin pages, hybrid navigation and no public brand lock-in.
- Workspace Composer, templates, module choices, appearance preferences, personalized dashboard, daily routines, recurrence, overnight planning, Routine Lab, goal milestones, habits, Life Mix, seven-day insights, account export and Routine Packs.
- Browser-local AI path with Transformers.js, WebGPU attempt and WASM/CPU fallback. No hosted inference API is called; models download on demand and are not bundled.
- Cloudflare static Worker/API proxy configuration, GitHub CI/security workflow templates, Node tests, backend source-contract checks, mocked Playwright E2E and PostgreSQL-backed Maven integration-test configuration.

## Checks completed in this environment

- 16 planner/workspace Node tests pass.
- Frontend and Cloudflare JavaScript syntax, frontend structure and local-link checks pass.
- Python source syntax and backend source-contract checks pass, including role/auth/billing/export checks, numeric Flyway migration ordering, legacy route quota parity, tier-aware Routine Lab gates and Pro cross-workspace gate presence.
- Pricing catalogue parity check passes for all 8 SKUs across Java, JSON, public pricing cards, registration selectors and billing selectors.
- Maven POM XML, Spring YAML, GitHub workflow YAML and catalogue JSON validate.
- Java 21 direct compilation and smoke test pass for subscription lifecycle, plan catalogue and entitlement core classes through `scripts/check_plan_java.sh`; the same check is placed in the backend CI job after Java setup.
- ZIP archive integrity is checked before handoff.

## Not verified or not ready

- Full Maven/Spring compile and application-context startup: Maven could not be provisioned in this environment because outbound DNS/network access was unavailable.
- Flyway migrations, Hibernate schema validation, JDBC/session/rate-limit SQL, webhook processing, cross-workspace aggregate query and tenant isolation against a running PostgreSQL instance: Docker/PostgreSQL is unavailable here.
- Browser E2E run: Chromium navigation to the local server is blocked in this environment (`ERR_BLOCKED_BY_ADMINISTRATOR`). CI is configured but has not returned a green workflow run.
- SMTP delivery, verified sending domain, SPF/DKIM/DMARC, bounces and recovery workflows.
- Razorpay merchant approval, matching test/live plans, method-specific recurring authorization, webhook retries/out-of-order behavior, refunds, plan changes and settlement reconciliation.
- Student verification provider agreements, SheerID programme and country/education eligibility, DigiLocker/NAD verifier approval and current-enrolment evidence.
- Real model download/inference, model-file licence inventory and device benchmarks across supported browsers.
- Cloudflare deployment, production Java hosting, TLS, secret storage, backup/restore, monitoring and operational runbooks.
- MFA for Administrator/Support, enforced CSP after browser compatibility testing, independent penetration testing, accessibility and load tests.
- Final brand/trademark/domain clearance, legal operator details, consumer disclosures and launch approval.

## Operational cautions

- The public brand remains neutral and `noindex,nofollow`; Cadence is an internal project codename only.
- Proposed price and cap values are not approved or activated. Do not create public live plans or enable public signup until the owner confirms the catalogue and release gates pass.
- Student pricing is disabled until an approved route proves age 18+, current higher-education enrolment and informed consent. Institutional email alone is not sufficient.
- A trusted browser profile is a first-party session token, not a physical-device identity. Do not use covert fingerprinting.
- The cross-workspace insights endpoint is Pro-gated and returns aggregate counts only; full workspace APIs remain owner-scoped so users can work with their own records.
- The subscription sweep has PostgreSQL advisory locking, but multi-instance production still needs durable outbox/provider reconciliation and integration tests.
- Keep production registration disabled until every release gate is passed.
- Keep `BILLING_CHECKOUT_ENABLED=false` until the owner approves the exact price/cap catalogue and a matching Razorpay sandbox plan exists for each enabled SKU.


## v0.13.0 update — public capacity transparency and annual insight history

- Public page now includes an accessible 8-SKU comparison table. It labels workspaces and trusted browser profiles as account-wide limits, and routines/goals/habits/Life Mix categories as per-workspace limits.
- JSON catalogue is schema version 3. Numeric values are cross-checked against Java PlanCatalog, public comparison rows, registration choices and billing pickers.
- Progress-history windows are enforced from the server-side plan: Plus Monthly 7 days, Plus Annual 30 days, Pro Monthly 30 days, Pro Annual 90 days. Longer datasets are grouped into weighted weekly chart buckets in the browser.
- INR price points remain as the owner's requested sandbox values; capacities are explicit and still require final confirmation before activation.
- India-first Razorpay policy and new preliminary coined-brand shortlist are documented. Public pages remain noindex pending trademark and domain clearance.
- Current environment tests: frontend structure, local links, backend contracts, plan catalogue parity, direct Java catalogue/entitlement smoke, JavaScript/Python syntax and 17 Node tests passed. Full Maven/Spring app and PostgreSQL tests remain unrun because Maven/Docker are not available; browser E2E still requires a green CI run.


## v0.14.0 update — privileged account MFA

- Added authenticator-app TOTP for Administrator and Support accounts.
- Added AES-256-GCM encryption of TOTP secrets, password re-check before enrollment, six-digit confirmation, and one-use five-minute login challenges stored as hashes.
- Added rate-limited enrollment, confirmation, disable and challenge verification endpoints.
- Mandatory privileged MFA gate defaults to enabled; privileged APIs are blocked until MFA is configured.
- Added `/mfa-setup.html` and the login challenge step.
- Added Flyway V11 for encrypted-secret fields and login challenges.
- Remaining MFA limitation: backup codes and self-service lost-authenticator recovery are not implemented. A verified operator recovery process is a production blocker.
- Verification in this environment: 17/17 Node tests, frontend structure/link checks, backend contract checks, plan catalogue consistency, JDK 21 plan-entitlement smoke test, JS syntax, YAML/POM parsing and RFC 6238/Base32 standalone vector check passed.
- Full Maven/Spring compile, PostgreSQL migration/runtime tests and browser end-to-end MFA tests remain unverified because Maven, Docker/PostgreSQL and a working browser test environment are unavailable.

## v0.15.0 update — privileged MFA recovery

- Added verified-email OTP recovery and verified-mobile OTP recovery for Administrator and Support accounts.
- Added Twilio SMS adapter and account mobile verification UI; SMS remains disabled until operator credentials are configured.
- Added migrations V12–V13, one-time OTP HMAC storage, ten-minute expiry, rate limits, audit events and forced authenticator re-enrollment.
- Passkey recovery is not implemented yet; standards-compliant WebAuthn relying-party integration remains a launch blocker.
- Verified: 17/17 frontend planner tests; frontend structure and link checks; backend contract check (13 ordered migrations); plan catalogue parity; Java plan catalogue smoke check; JS syntax; POM XML/YAML parse; ZIP integrity.
- Not verified: Maven/Spring compilation and JUnit suite (Maven unavailable), PostgreSQL migration integration (Docker unavailable), real SMTP/Twilio delivery, browser end-to-end recovery, independent security audit, or production deployment.


## v0.15.1 update — Windows local development and beta plan

- Added a Windows PowerShell launcher for PostgreSQL, Spring Boot API and frontend preview.
- Added local-only configuration with registration enabled, local-only generated secrets and checkout disabled.
- Improved API-offline diagnostics in the browser so a static-only preview explains why account features are unavailable.
- Added a Windows setup/troubleshooting guide and a private-beta plan for students, job seekers and working professionals.
- Owner selected private beta before public launch.


## v0.15.2 — Security regression and release hygiene

- Routine Lab entitlement checks now share one guard across legacy and multi-workspace endpoints, reducing the risk of the two paths drifting apart.
- Seven focused backend regression cases cover ID-less records, changed/new overrides, grandfathered unchanged overrides and plan-allowed/disallowed modes.
- Release packaging excludes local environment secrets and local runtime data; archive hygiene is checked in CI.
- Existing local Mailpit, dashboard overview and workspace navigation improvements are retained.
- Passkey/WebAuthn recovery is not implemented in this release. Public CSP enforcement, independent security testing, production SMTP, payment activation and deployment gates remain open.


## v0.16.0 — Privileged MFA backup codes

- Added ten one-time backup codes for Administrator and Support accounts. Generation requires password re-authentication plus a current TOTP; codes are HMAC-SHA-256 hashed using the configured rate-limit secret and consumed atomically.
- Backup codes do not disable MFA. Email/mobile MFA recovery and MFA disable clear all remaining backup codes.
- Added authenticated setup UI and login recovery UI, plus Flyway V16.
- Direct Java smoke validation covers Base32 format and pepper-bound digest behavior.
- WebAuthn/passkeys, production provider integrations and independent security testing remain outstanding.
