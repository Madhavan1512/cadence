# Release review — v0.14.0

## Delivered

- Added privileged-account TOTP MFA for Administrator and Support roles.
- Added AES-256-GCM secret encryption, one-time hashed login challenges, expiry/replay protection, rate limits and a production enforcement gate.
- Added a dedicated MFA setup page and authenticator challenge step to login.
- Added Flyway migration V11 and documented production secret configuration and recovery limitations.

## Verification

- Existing Node planner/workspace tests: 17/17 passed.
- Frontend structure: passed (22 required files).
- Local HTML asset/link check: passed.
- Backend source-contract check: passed (14 components, 11 ordered migrations).
- Plan catalogue consistency: passed for eight SKUs and all public/backend price/capacity values.
- JDK 21 direct plan-entitlement smoke test: passed before MFA changes; rerun in this release.
- RFC 6238 SHA1 vector and Base32 round-trip standalone checks: passed; full JUnit suite requires Maven.
- Full Maven/Spring compilation and PostgreSQL integration are not run in this environment because Maven and Docker are unavailable.
- Static HTTP smoke: homepage, login, MFA setup, admin shell, auth scripts and robots.txt all returned HTTP 200.
- Browser end-to-end MFA and role-gate tests remain outstanding.

## Not production approved

The project still needs full backend/runtime and browser integration tests, external payment/email provider validation, legal and trademark clearance, operational recovery design, hosting, monitoring, backups and a successful staging deployment. Razorpay checkout remains disabled by default. Student checkout remains disabled pending approved verification. Public brand remains neutral and noindex until clearance.
