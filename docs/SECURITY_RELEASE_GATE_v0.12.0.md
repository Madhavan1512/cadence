# Security release gate — v0.12.0

This is a pre-launch checklist, not a claim of certification or penetration-test completion.

## Current controls present in source

- BCrypt password hashing (work factor 12), session fixation protection, server-side sessions and CSRF protection.
- One-time email verification and password reset tokens; generic reset response; rate limits by account/IP using configured HMAC key.
- Customer/Support/Administrator role routing; customer workspace ownership isolation in service layer.
- Trusted browser-profile sessions with server-issued token, session binding, configurable per-plan count, logout/revoke/reset controls. Not physical device fingerprinting.
- Account-row locking for quota writes and checkout; PostgreSQL advisory lock for scheduled subscription sweeps.
- Webhook HMAC validation, event-ID idempotency and provider subscription reconciliation foundations.
- Data export remains available after downgrade; existing records are retained when plan caps are reduced.
- Checkout disabled by default through `BILLING_CHECKOUT_ENABLED=false`.
- Public registration disabled by application default; do not enable until mail, abuse controls and release gates are tested.
- `X-Content-Type-Options`, frame denial, referrer policy, CSP report-only and restrictive permissions policy headers configured.
- CodeQL and Dependabot workflow files included.

## Still required before paid public launch

- Full dependency/SCA and secret scans on the actual pushed repository.
- MFA for Administrator and Support; ideally require phishing-resistant MFA for administrators.
- Independent threat model and penetration test (ASVS Level 2 target; not certified).
- Verify authorization on every controller and object identifier; automated tenant-isolation tests for every data path.
- Review CSRF, CORS, session cookie, origin/host header and Cloudflare forwarding configuration in production.
- Resolve CSP report-only violations then enforce a nonce/hash-based policy; do not broadly allow `unsafe-inline` or `unsafe-eval` without a documented exception.
- Validate upload/import size and JSON depth/node limits; fuzz malformed imports and test spreadsheet/HTML/script injection.
- Verify rate limiting with multiple backend replicas and load; in-memory limits are not adequate for horizontally scaled production unless backed by a shared store.
- Encrypt backups and sensitive identity-verification records; minimise raw identity data and retain only provider references/status where possible.
- Audit admin/support access and protect export of customer data; no support role should access private journal content by default.
- Test deletion/export workflows, retention schedule, account closure with active payment subscriptions, refund handling, incident notification and restore drills.
- Run SAST, DAST, dependency scans, load tests and external security assessment; remediate all critical/high findings before launch.

## Secret and operator rules

- Never commit `.env`, gateway keys, webhook secret, SMTP credentials, bootstrap admin credentials or student-verifier client secrets.
- Store production secrets in a managed secret store; rotate all bootstrap and test secrets before launch.
- Do not send bank details, OTPs, PINs or identity documents through ChatGPT. Enter merchant settlement details directly with the payment gateway.
