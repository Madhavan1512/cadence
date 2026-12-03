# Security release gate — v0.14.0

## Implemented in this pass

- RFC 6238 TOTP support for Administrator and Support accounts.
- AES-256-GCM encryption of authenticator secrets at rest, with an external 32-byte base64 key.
- Password re-check before MFA enrollment, six-digit enrollment confirmation and TOTP verification to disable.
- Five-minute, single-use, hashed login challenges for privileged accounts with MFA enabled.
- Rate limiting for MFA enrollment, confirmation, disable and challenge verification.
- Configurable privileged MFA enforcement; defaults to enabled and blocks privileged API use until setup.
- Password reset removes outstanding MFA login challenges.
- Noindex/no-store MFA setup page and login challenge UI.

## Still required before production

- Full Maven/Spring compile and PostgreSQL migration/runtime tests.
- Test admin and support MFA in a real browser against PostgreSQL, including replay, expiry, invalid code, clock drift and concurrent challenge use.
- Recovery process and preferably one-time backup codes; FIDO2/passkeys can follow.
- External DAST/penetration test and OWASP ASVS Level 2 review.
- Enforce CSP only after testing the browser-side AI runtime and all required model/CDN origins.
- Verify TLS, secure cookies, secret-manager access, backups, restore and alerting.
- Complete role escalation/demotion review and audit-event retention policy.

Do not interpret source-level checks or standalone TOTP tests as a production security certification.
