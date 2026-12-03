# Personal productivity workspace — SaaS foundation v0.16.0

> **Public brand pending clearance.** Cadence is an internal project codename only. The current public UI is intentionally neutral and remains `noindex,nofollow` until a brand, legal operator details and canonical domain are approved.

This is a modular HTML/CSS/JavaScript frontend with a Java 21 / Spring Boot backend foundation and PostgreSQL/Flyway migrations. It is a development source package, **not a production-approved service**. Maven/PostgreSQL runtime, external integrations and production deployment still need successful validation.

## v0.16.0 additions

See `docs/PHASE1_TO_PHASE4_EVALUATION.md` for the exact product-evaluation checklist and `docs/UPGRADE_v0.16.0.md` for a database-preserving upgrade path.

- Administrator and Support accounts can generate ten one-time MFA backup codes after password and TOTP re-authentication. Codes are HMAC-protected at rest, single-use, and invalidated on regeneration or MFA recovery. See `docs/MFA_BACKUP_CODES_v0.16.0.md`.

## v0.15.2 additions

- Windows local development launcher and troubleshooting guide for the full PostgreSQL + Spring Boot + frontend stack.
- API-offline messaging instead of silently redirecting to login when the workspace cannot reach the backend.
- Private beta plan for students, job seekers and working professionals; beta precedes public launch.

## v0.14 additions

- Privileged Administrator and Support accounts can enrol authenticator-app TOTP; setup requires password re-check and code confirmation.
- Authenticator secrets are encrypted at rest with AES-256-GCM using `MFA_ENCRYPTION_KEY`; login uses five-minute single-use hashed challenges.
- `PRIVILEGED_MFA_REQUIRED` defaults to true and restricts privileged APIs until MFA setup is complete.
- Privileged MFA recovery supports verified-email OTP and verified-mobile OTP (Twilio adapter); both force authenticator re-enrollment. Passkey/WebAuthn remains a documented launch blocker. Backup codes are now available as an additional one-time recovery method. See `docs/MFA_RECOVERY_v0.15.0.md`, `docs/MFA_OPERATIONS_v0.14.0.md`, and `docs/SECURITY_RELEASE_GATE_v0.14.0.md`.

## v0.13 additions

- Public pricing comparison table that explicitly labels account-wide limits versus per-workspace item limits.
- Capacity values synchronised across the JSON catalogue, Java `PlanSpec`, public pricing table, registration choices and billing picker; automated checker verifies all numeric fields.
- Paid progress-history windows are now entitlements enforced by the backend: Plus Monthly 7 days, Plus Annual 30 days, Pro Monthly 30 days, Pro Annual 90 days. The UI groups longer windows into weekly buckets to keep the chart usable.
- Annual Essential unlocks all four Routine Lab modes (Essential Monthly includes Balance and Focus only); every annual paid tier has higher workspace, trusted-browser-profile, routine, goal, habit and Life Mix allowances than its monthly counterpart.
- Brand exploration updated with a preliminary coined-name shortlist. No name is legally/domain cleared or selected.
- India-first launch policy: INR / Razorpay initially; international payment and student-verification providers remain future expansion work.

## Included product foundation

- Separate public, login, registration, email verification, password reset, customer, support, administrator and student-eligibility pages.
- Hybrid navigation: smooth anchor navigation on public pages and in-place section navigation in the authenticated workspace.
- Session authentication foundation, BCrypt password storage, one-time email/password reset tokens, CSRF, customer/support/admin roles, and trusted browser-profile session controls.
- Account-scoped workspace persistence, multiple workspaces, module/section validation, item quotas, export and import.
- Daily planner, recurrence, overnight schedules, habit check-ins, goal milestones, Life Mix time tracking, Routine Lab scenarios, starter templates and personalised dashboard.
- Local AI path using Transformers.js with smaller/larger Qwen ONNX models and WebGPU/WASM fallback. AI model selection is hardware-led and independent of subscription tier. Upstream model/runtime/licence credits are visible. No paid hosted inference API is used; model files download on demand and are not bundled here.
- Razorpay subscription and webhook foundations; 30-day payment-method-authorised trial, one-time trial tracking, 24-hour export grace, restricted-Free downgrade and data retention. Checkout is hard-disabled by default with `BILLING_CHECKOUT_ENABLED=false`.
- Tiered plan catalogue and server-side entitlement checks across current and legacy write APIs, browser-profile caps, tier-aware upgrade recommendations, adult-student verification status gates, and PostgreSQL advisory-lock protection for the subscription sweep.
- Cloudflare Worker/static-asset configuration, GitHub CI/security workflow templates and deployment documentation.

## India-first pricing and capacity proposal

**Prices are retained exactly as requested for sandbox validation only.** They are not live offers; checkout remains disabled. Capacity values are now made explicit in the public comparison table and below. Caps are proposals for owner review before activation.

| Plan | Price | Workspaces/account | Trusted browser profiles/account | Routines/workspace | Goals/workspace | Habits/workspace | Life Mix categories/workspace | Advanced history | Additional features |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Free Preview | ₹0 | 1 | 1 | 5 | 3 | 5 | 3 | — | Preview modules, basic insights, no Routine Lab |
| Essential Monthly | ₹249/month | 2 | 2 | 50 | 25 | 25 | 10 | — | All modules; Routine Lab Balance/Focus |
| Essential Annual | ₹1,999/year | 3 | 3 | 100 | 40 | 50 | 15 | — | All Routine Lab modes; higher caps |
| Plus Monthly | ₹399/month | 4 | 3 | 200 | 100 | 100 | 25 | 7 days | Advanced insights |
| Plus Annual | ₹3,199/year | 5 | 4 | 300 | 150 | 150 | 40 | 30 days | Longer progress history; higher caps |
| Pro Monthly | ₹699/month | 8 | 4 | 500 | 250 | 250 | 60 | 30 days | Advanced insights and cross-workspace aggregates |
| Pro Annual | ₹5,599/year | 10 | 5 | 1,000 | 500 | 500 | 100 | 90 days | Longest history; highest caps; cross-workspace aggregates |
| Student Annual | ₹1,499/year | 3 | 3 | 100 | 40 | 50 | 15 | — | Essential Annual level; adults 18+ currently enrolled in higher education; disabled pending verification provider approval |

**Limit scope:** workspace count and trusted browser-profile count are per account. Routines, goals, habits and Life Mix categories are per workspace. A trusted browser profile is a first-party session slot, not a claim about physical hardware and not an excuse to fingerprint users. Users need a secure revoke/reset route.

**AI:** the plan does not select or cap the AI model. Users choose a locally compatible model based on device memory/storage/browser support; the product must explain that this is approximate. Never conceal the actual model publisher/licence: friendly preset names can be shown, with source and licence credits available.

**Student offer:** adult 18+ current higher-education enrolment is required. SheerID may be used only where its contract covers the market and segment. DigiLocker/NAD can provide academic-award evidence where records exist, but it is not a universal current-enrolment status check. Institutional email alone is insufficient. Student checkout remains disabled until an approved route proves both adult age and current enrolment, and records consent.

## Brand and SEO

The selected brand personality is premium; the naming brief is a single coined word that is easy to pronounce, remember and spell. No public brand candidate has passed preliminary screening. Earlier leads such as Lomivo and Orluma were withdrawn after close/adjacent uses surfaced. Generate a fresh coined-name shortlist, then complete official IP India, WIPO/target-country trademark, registrar RDAP/domain, app-store and social-handle checks with counsel before deciding. Do not change canonical/branding or remove `noindex,nofollow` before clearance and a real hostname. A brand alone does not deliver SEO: publish useful, original topic pages for routine planning, habit tracking, goal planning, weekly time budgeting and personal productivity, with technical SEO and Search Console monitoring.

## Local development

For Windows, the recommended one-command local stack launcher and troubleshooting guide are in `docs/LOCAL_DEVELOPMENT_WINDOWS.md`. Run `powershell -ExecutionPolicy Bypass -File .\scripts\start-local-windows.ps1` from the project root. The launcher starts PostgreSQL, Mailpit, the Spring Boot API and the static frontend; merely serving the static files does not enable account-backed features.

Prerequisites: Java 21, Maven 3.9+, Docker Compose, Node.js 20+, Python 3.10+.

1. Copy `.env.example` to `.env`. Template fails closed: public registration and billing are disabled; secure cookies are on. For local HTTP-only development, set `COOKIE_SECURE=false`; enable local registration only with a mail sink. Never commit `.env`.
2. Start PostgreSQL: `docker compose up -d postgres`.
3. Run API: `cd backend && mvn spring-boot:run`.
4. Run static frontend: `cd frontend/public && python -m http.server 8080`.
5. Open `http://localhost:8025` for local verification and password-reset email. Keep production registration disabled until release gates are passed.

## Checks performed in this environment

- Run `node --test frontend/tests/*.test.mjs` for planner/workspace tests.
- Run `python scripts/check_frontend.py`, `python scripts/check_links.py`, `python scripts/check_backend_contract.py` and `python scripts/check_plan_catalog.py`.
- Run `bash scripts/check_plan_java.sh` for direct JDK 21 compilation and catalogue/entitlement smoke tests.
- Run JavaScript syntax checks: `for file in frontend/public/assets/*.js cloudflare/worker.js; do node --check "$file"; done`.
- Full Maven/Spring application start and PostgreSQL integration still require Maven and Docker/PostgreSQL; do not infer they passed from source-contract checks.
- Playwright browser E2E is configured in CI but this container previously blocked Chromium access to the local test server. Require successful CI result before release.

## Launch blockers

1. Final brand and legal trademark/domain checks; then set public canonical origin and enable SEO indexing.
2. Owner/operator details, approved Terms/Privacy, consumer renewal/cancellation/refund disclosures, India DPDP review and grievance contact.
3. Production Java host and managed PostgreSQL with TLS, secret management, monitoring, backups and restore drill.
4. Verified transactional email sender and SPF/DKIM/DMARC, bounce and abuse controls.
5. Razorpay merchant KYC, exact test plans and webhook/refund/failed-payment/settlement tests; checkout remains disabled by default.
6. Approved adult-student verification provider route for current enrolment; student checkout remains disabled.
7. MFA for admin/support, enforced CSP after compatibility tests, DAST/penetration test, tenant isolation integration tests, accessibility and load tests.
8. Local AI model and third-party licence inventory, download integrity and device/browser benchmarking.
9. Successful GitHub CI, staging deployment, full billing lifecycle checks, monitoring and rollback rehearsal.

Keep the public brand neutral and `noindex,nofollow` until the name and hostname are approved. Keep registration and checkout disabled until the end-to-end launch gates have passed.


## Building a safe source release

Run `python scripts/package_release.py` from the project root. The generated ZIP is placed in `dist/` and excludes `.env.local`, other non-template environment files, private keys, local databases, logs, build output and dependency folders. The archive is checked automatically; CI repeats the hygiene check.
