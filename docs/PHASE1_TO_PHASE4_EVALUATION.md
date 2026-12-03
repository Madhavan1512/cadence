# Phase 1–4 product evaluation status — v0.16.0

This release is intended to let the owner evaluate the local product and decide whether a paid hosting deployment is worthwhile. It is not a claim of production certification.

## Phase 1 — Verify the release

- [x] Frontend Node test suite: 17/17 passed in the packaging environment.
- [x] Frontend structure, local links, source-contract checks and plan-catalogue parity passed.
- [x] Java 21 direct smoke checks for plan entitlements and backup-code support passed.
- [ ] Full Maven/Spring Boot compilation and JUnit suite: not run here (Maven unavailable).
- [ ] Flyway V1–V16 against PostgreSQL, Hibernate validation and tenant-isolation integration tests: not run here (Docker/PostgreSQL unavailable).
- [ ] Full browser E2E and accessibility pass: not run against a running application here.

## Phase 2 — Security and account protection

- [x] Session authentication, password hashing, CSRF, email verification and password-reset foundations.
- [x] Privileged TOTP MFA, encrypted secrets, five-minute login challenges and verified email/mobile recovery.
- [x] Ten one-time MFA backup codes, password + TOTP re-authentication, HMAC digests, atomic single-use redemption and rate limiting.
- [x] Customer account deletion and trusted browser-profile revocation foundations.
- [ ] WebAuthn/passkey registration, attestation and assertion verification: not implemented.
- [ ] Enforce CSP: currently report-only; browser resource inventory and staged compatibility testing remain.
- [ ] Independent DAST/penetration testing, admin/support operational review and formal threat model remain.

## Phase 3 — Product completeness

- [x] Workspace composer/templates, multiple workspaces, planner, recurrence, goals, habits, Life Mix, Routine Lab, insights and on-device AI path.
- [x] Account-wide and per-workspace plan caps enforced server-side, including legacy workspace APIs.
- [x] Workspace import/export and account-level data export.
- [x] Self-service account deletion flow and device-session management UI.
- [ ] Full browser-based regression, cross-device compatibility, accessibility and performance/load testing remain.
- [ ] AI model download/inference and licensing inventory must be validated on representative devices before commercial release.

## Phase 4 — Payments and subscriptions

- [x] India-first INR plan catalogue with the owner's existing prices and capacity values preserved.
- [x] Razorpay API client, matching-plan amount/currency/interval validation, checkout gating and subscription cancellation foundation.
- [x] Webhook HMAC verification, provider event idempotency and lifecycle state transitions.
- [x] Server-side feature/capacity entitlements, one-time 30-day trial tracking, export grace and restricted-Free downgrade.
- [x] Adult 18+ and current higher-education enrollment evidence gates; student offer remains unavailable by default.
- [ ] Razorpay merchant credentials, sandbox plan IDs, live webhook delivery and provider lifecycle certification require the owner's merchant account.
- [ ] Student verification contract, credentials, callback/webhook validation and approval require an approved provider.
- [ ] Refund, chargeback, settlement and accounting reconciliation must be verified with the payment provider before charging customers.

## Decision for Hostinger

You can use this build to evaluate the product locally before paying for hosting. Do not enable public registration or checkout merely because the application starts. Hosting is a separate Phase 5 decision; production launch additionally requires the blocked security, provider, legal, backup/restore and operational gates above.
