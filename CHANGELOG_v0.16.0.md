# v0.16.0 — Privileged MFA backup codes

## Added
- Ten one-time backup codes for Administrator and Support accounts.
- Backup-code generation requires password re-authentication and a current TOTP code.
- Backup codes are Base32, HMAC-SHA-256 hashed at rest, one-use, and rate-limited at generation and login.
- Login UI supports one-time backup-code authentication without disabling the authenticator.
- Recovery by verified email/mobile and MFA disable invalidate any remaining backup codes.
- Flyway V16 adds the backup-code table and a partial index for unused codes.

## Validation
- Existing frontend tests and static contract checks must be rerun.
- Direct Java smoke test now covers backup-code format, digest length and pepper binding.
- Full Maven/JUnit/Spring/PostgreSQL integration tests remain required on the Windows development environment; Maven is unavailable in this packaging environment.

## Still not complete for public launch
- WebAuthn/passkey registration and authentication.
- Real Razorpay sandbox credentials, plan IDs, webhook samples and merchant-side lifecycle verification.
- Student verification provider contract, credentials, callbacks and approval.
- Enforced CSP after staged browser testing; external DAST/penetration test.
- Production email/SMS provider setup and delivery reputation.
