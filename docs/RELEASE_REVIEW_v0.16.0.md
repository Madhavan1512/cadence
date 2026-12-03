# Product-evaluation build v0.16.0

## What this release adds

- Privileged MFA one-time backup codes: generation after password + TOTP re-authentication, HMAC digest storage, atomic one-time consumption, login UI, rate limits, audit events and invalidation on re-generation/MFA recovery/disable.
- Flyway V16 adds `mfa_backup_code`; existing workspace data is untouched.
- Direct Java smoke checks include backup-code generation and pepper-bound digest behavior.
- Existing planner, workspace, plan-catalogue, quota, export/import, account deletion and Razorpay lifecycle foundations are retained from v0.15.2.

## Checks performed in this packaging environment

- Node frontend tests: 17/17 passed.
- Frontend structure and local-link checks: passed.
- Backend source-contract checks: passed; 16 ordered migrations.
- Plan catalogue consistency: passed (8 SKUs and price/cap parity).
- Direct Java 21 plan/entitlement/backup-code smoke checks: passed.
- JavaScript syntax checks: passed.
- Python script syntax checks: passed.
- Release ZIP hygiene and archive integrity: checked during packaging.

## Not executed here

- Full Maven/Spring Boot compile and JUnit suite: Maven is not installed and outbound DNS is unavailable in this environment.
- Flyway V1–V16 against PostgreSQL, Hibernate validation, JDBC behavior and tenant-isolation integration tests: no PostgreSQL/Docker runtime is available here.
- Real browser E2E and accessibility testing against a running full stack.
- Live Razorpay test-mode plan creation, checkout authorization, real webhook deliveries, cancellation, failed-payment retries, refunds and reconciliation.
- Real SMTP/Twilio delivery, model downloads/inference, load/DAST/penetration testing.

## Phase 1–4 completion boundary

The source contains the core account, workspace, data export/import/deletion, plan catalogue, entitlement, subscription, Razorpay client/webhook and student-verification gates. The backup-code recovery path is added in this release. This is a **local product-evaluation candidate**, not a verified production-ready SaaS release.

The following require external providers, full integration testing or independent review and therefore remain blocked rather than being simulated:

1. WebAuthn/passkey registration and authentication.
2. Real Razorpay merchant configuration and sandbox lifecycle certification.
3. Approved adult/current-enrolment student-verification provider and callback integration.
4. Production email/SMS sender setup and delivery validation.
5. Enforced CSP after browser resource audit; independent DAST/penetration testing.
6. Full Maven/JUnit/PostgreSQL integration run and browser E2E run on a working environment.

## Safe operating mode

- Keep `PUBLIC_REGISTRATION_ENABLED=false` for a public-facing deployment until release approval. Local private testing may use the local-only launcher and local Mailpit configuration.
- Keep `BILLING_CHECKOUT_ENABLED=false`; do not enable it with blank or unverified Razorpay plan IDs.
- Keep student offer disabled until a contracted verifier is approved and tested.
- Keep `.env.local` private. Do not rotate `MFA_ENCRYPTION_KEY` without re-enrolling/re-encrypting existing MFA secrets. Rotating `RATE_LIMIT_HASH_SECRET` invalidates outstanding OTP and backup-code digests.
- Preserve the PostgreSQL volume. Never run `docker compose down -v` for an upgrade.
