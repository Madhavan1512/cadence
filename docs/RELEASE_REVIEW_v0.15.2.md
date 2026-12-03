# Cadence v0.15.2 release review

## Scope

This is a local-development and security-regression release based on the user's tested v0.15.1 working tree. It preserves the Mailpit setup, dashboard overview, responsive workspace navigation and existing backend fixes.

## Changes

- Both legacy and multi-workspace write/import paths now call one shared `RoutineLabEntitlementGuard`.
- Seven focused Java tests cover ID-less schedule overrides, new overrides, plan-allowed modes, unsupported/blank modes, ordinary routines and grandfathered unchanged schedules.
- Local PostgreSQL and Mailpit port mappings bind to `127.0.0.1`, not every host interface.
- Release ZIP generation excludes `.env`, `.env.local`, all non-template `.env.*` files, private keys, local databases, logs, build outputs and dependency directories.
- Release archive hygiene is validated in CI.
- Personal test-account and machine-path details were removed from the distributable test report.

## Validation in this build environment

- Frontend Node tests: 17 passed.
- Frontend structure check: passed.
- Local HTML asset/link check: passed.
- Backend contract check: passed; 15 ordered migrations detected.
- Plan catalogue consistency: passed (8 plans).
- JavaScript syntax checks: passed.
- Release ZIP hygiene: passed; 170 files; `.env.local` absent.
- ZIP integrity: passed.

Maven is not installed in this build environment, so the seven new Java unit tests, full Maven suite and PostgreSQL integration suite were not executed here. The user's supplied v0.15.1 report records 20 backend tests and one PostgreSQL integration test passing before this follow-up. Re-run `mvn test` on the user's Windows setup to validate v0.15.2.

## Open public-launch blockers

1. WebAuthn/passkey recovery is not implemented.
2. CSP is report-only; inventory inline scripts/styles and model/CDN resources, then enforce a tested policy in staging.
3. Production SMTP sender/domain authentication (SPF, DKIM, DMARC) is not configured.
4. Twilio SMS recovery is not configured.
5. Razorpay plans, credentials, webhooks, refunds and settlement lifecycle are not verified.
6. Student verification provider and approval callbacks are not live.
7. Managed PostgreSQL, TLS, secrets manager, backups, restore drills and monitoring are not established.
8. Production DAST/penetration test and independent tenant-isolation/browser security review remain outstanding.
9. Legal entity/operator details, approved Terms/Privacy, brand/domain clearance and public indexing approval remain outstanding.
10. Public registration and checkout must remain disabled until all launch gates pass.

## Safe local operation

- Keep `.env.local` local and out of ZIPs/source control.
- Keep `PUBLIC_REGISTRATION_ENABLED=true` only for local/private development.
- Keep `BILLING_CHECKOUT_ENABLED=false`.
- Do not run `docker compose down -v`; use `docker compose --env-file .env.local down` to stop services without deleting PostgreSQL data.
