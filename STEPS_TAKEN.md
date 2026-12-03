# Cadence v0.15.1 Local Setup and Test Report

## Project version

- Used the v0.15.1 package from `<local Downloads folder>\Cadence_SaaS_Foundation_v0.15.1.zip`.
- Installed prerequisites into clean locations while preserving v0.15.0.
- Java 21.0.13.1 is available.
- Maven 3.9.11 was downloaded to `C:\Tools\apache-maven-3.9.11`.
- Python 3.12.10 and Node.js 26.14.0 are available.
- Docker Desktop and Docker Compose are running.

## Setup completed

1. Extracted the project.
2. Created `.env.local` from `.env.local.example`.
3. Added PostgreSQL and local Mailpit services to Docker Compose.
4. Patched the Windows launcher to start PostgreSQL and Mailpit.
5. Patched Java 21 detection for PowerShell compatibility.
6. Started the frontend on port 8080.
7. Started the Spring Boot API on port 8081.
8. Opened Mailpit at `http://localhost:8025`.
9. Enabled local SMTP delivery in `.env.local`.
10. Resent verification for the existing account and verified the Mailpit end-to-end flow.
11. Sent a password-reset message for the existing account.
12. Made the workspace sidebar scrollable and kept account actions visible on mobile.
13. Changed the post-login customer landing page to a usable overview.
14. Added a higher-contrast dark-green workspace navigation theme with clearer active states and visible account actions.
15. Closed the Routine Lab entitlement bypass in both legacy and multi-workspace API paths.

## Login diagnosis

The existing local test account existed but was initially unverified.

The login endpoint uses `AppUser.isEnabled()`, which requires both:

- `email_verified_at` is set
- `disabled_at` is null

Email delivery was originally disabled, so this account could not receive a verification link. I enabled Mailpit, added the SMTP configuration, resent verification, received the message, and verified the account. A password-reset message was then sent to Mailpit successfully.

The next password reset step must be completed by opening the reset link in Mailpit and choosing a password. I did not guess or overwrite the account password.

## Feature test status

### Working

- API health endpoint
- PostgreSQL startup and migrations
- Frontend asset and route serving
- Registration endpoint
- Email verification with local Mailpit delivery
- Password-reset link delivery
- Login for verified accounts
- End-to-end synthetic test: register, receive Mailpit verification email, verify, and log in
- Logout/login session behavior
- Workspace persistence after browser reload
- Routines
- Goals
- Habits
- Plan and entitlement catalog
- Account isolation between separate accounts
- Database integration test
- 20 backend tests
- 17 frontend tests
- 200/200 health stress responses
- 100/100 billing-catalog stress responses

### Local configuration required

- PostgreSQL: Docker Compose
- Local verification email: Mailpit on `http://localhost:8025`
- Password reset: Mailpit
- Privileged email recovery: Mailpit

### Not working or unavailable until external configuration is provided

- Real public email delivery: no production SMTP sender is configured
- Twilio mobile OTP/SMS recovery: Twilio credentials and sender are blank
- Razorpay checkout: checkout is disabled and Razorpay credentials/plan IDs are blank
- Razorpay webhook production activation: requires test plans and merchant credentials
- Student verification: provider is read-only/disabled until an approved provider is configured
- Production deployment, DNS, TLS, legal contacts and external monitoring

## Backend defects repaired

1. Missing `SubscriptionPlan` import in `AuthController`.
2. Incorrect Spring Security context import.
3. Jackson 3 renamed `fieldNames()` to `propertyNames()` and `isContainerNode()` to `isContainer()`.
4. Missing Spring Boot Flyway starter.
5. Added forward Flyway migrations V14 and V15 for CHAR/VARCHAR mismatches.
6. Added missing `RestClient.Builder` bean.
7. Changed the database integration test to a mock servlet web context.
8. Enabled local Mailpit SMTP delivery.
9. Added clearer login and registration verification guidance.
10. Closed ID-less routine override checks in both workspace controller paths.
11. Improved the post-login overview and authenticated-page contrast.

## Public release security review

| # | Severity | Area | Finding | Status |
|---|----------|------|---------|--------|
| 1 | 🟠 HIGH | Routine Lab entitlement | ID-less routine entries could carry schedule overrides without the plan restriction | Fixed in both API paths |
| 2 | 🟠 HIGH | CSP | `_headers` uses `Content-Security-Policy-Report-Only`; production enforcement is not complete | Remaining public-launch blocker |
| 3 | 🟡 MEDIUM | Deployment | The local Compose stack exposes PostgreSQL and Mailpit-style local services and must not be used as public hosting | Remaining public-launch blocker |
| 4 | 🟡 MEDIUM | Billing | Razorpay credentials, plan IDs, webhooks, refunds and settlement lifecycle are unverified | Remaining public-launch blocker |
| 5 | 🟡 MEDIUM | Legal/brand | Brand, domain, operator details, approved Terms/Privacy and public indexing remain incomplete | Remaining public-launch blocker |
| 6 | ⚪ LOW | Recovery | Passkey and Twilio/SMS recovery remain incomplete | Remaining public-launch blocker |

Additional public-release blockers:

- Registration and checkout remain disabled by default.
- Production SMTP requires a verified sender/domain with SPF, DKIM and DMARC.
- Managed PostgreSQL, TLS, secrets storage, backups, restore exercises and monitoring are not established.
- A production DAST/penetration test and independent browser tenant-isolation tests are not complete.
- Staff/admin MFA and privileged recovery are not production-complete.
- Student verification provider callbacks and approval flow are not live.
- Public legal documents remain launch drafts.

## Personal/local usability result

Cadence is usable by you locally as a complete account-backed personal workspace. The locally verified flows include registration, Mailpit verification, login, logout/login, routines, goals, habits, reload persistence and account isolation.

The authenticated UI now opens on the dashboard overview, with a higher-contrast dark-green sidebar, clearer selected navigation, larger usable workspace content and mobile account actions.

It is not ready for public use or public payments. Keep `PUBLIC_REGISTRATION_ENABLED=false` and `BILLING_CHECKOUT_ENABLED=false` for local/private use until the remaining public-release blockers are closed.

## Backend test result

`mvn test` passed 20 tests with 0 failures and 0 errors. It includes one real PostgreSQL/Flyway/workspace-isolation integration test.

## Remaining cleanup

- Do not run `docker compose down -v`; that deletes the PostgreSQL volume and local test data.
- Use `docker compose --env-file .env.local down` to stop containers while retaining the volume.


## v0.15.2 follow-up hardening

- Shared Routine Lab entitlement guard is now used by both `/api/workspace` and `/api/workspaces` write/import paths.
- Added seven backend unit regression cases for ID-less overrides, new overrides, allowed/disallowed modes, blank modes and grandfathered existing overrides.
- Added release packaging and archive hygiene checks. Release ZIPs omit `.env.local`, non-template environment files, private keys, local databases, logs, build output and dependency directories.
- Existing Mailpit launcher, improved dashboard and sidebar changes from this working tree are preserved.
- Passkey/WebAuthn recovery is still a release blocker; it has not been faked or marked complete.
