# Release review — v0.9.0

## What this release changes

- Workspace-scoped customer documents and workspace creation API foundations.
- Free and paid entitlement mapping: Free is a deliberate preview; all paid durations have the same paid feature set.
- Trusted browser-profile session limit foundations (one Free, five paid as a provisional cap) with listing, revocation and password-confirmed reset.
- Student verification schema and design only; student signup/checkout stays disabled.
- On-device AI model presets with transparent model attribution/licence disclosures.
- Security scanning workflow and Dependabot for Maven/npm/GitHub Actions.
- Concurrency hardening for per-account workspace and browser-profile quotas.
- Password reset revokes persistent Spring sessions and browser-profile registrations.

## Checks executed in this environment

- Node planner suite: 16 tests pass.
- All frontend JavaScript and Cloudflare Worker source syntax checks pass.
- Frontend structure and local asset/link checks pass.
- Backend source-contract checker passes, including per-account row locking for workspace/device quota enforcement and browser-profile revocation on password change.
- YAML/POM/migration syntax and ordering checks pass.
- Java 21 is installed, but Maven is not; Docker/PostgreSQL is not available.
- Chromium is installed but browser navigation to the local test server is blocked by the environment. The E2E test is configured in GitHub Actions but a green CI run is still required.

## Not claimed

This release is not production-ready or security-certified. No complete Maven/Spring build or PostgreSQL integration test has run in this environment. No external penetration test, staff MFA, enforceable production CSP, production mail, merchant onboarding, live checkout or deployment is complete.


## Superseded by v0.10.0
The v0.9 single paid bundle policy is obsolete. See `docs/COMMERCIAL_MODEL_v0.10.0.md` and `docs/PLAN_ENTITLEMENTS.md` for the tiered monthly/annual entitlements.
