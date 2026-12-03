# Privileged account MFA — v0.14.0

## Scope

Administrator and Support accounts use authenticator-app TOTP (RFC 6238, six digits, 30-second period). Customer accounts are not forced into this flow. Enrollment requires a recent password re-check, then a six-digit confirmation. TOTP secrets are encrypted at rest using AES-256-GCM; the raw secret is shown only once during enrollment. Login uses a random, five-minute, one-use challenge whose SHA-256 hash is stored in PostgreSQL. Challenge verification is rate-limited and accepts a one-step clock-drift window.

## Required production configuration

- `MFA_ENCRYPTION_KEY`: base64-encoded 32 random bytes. Generate with `openssl rand -base64 32` and store in the hosting provider's secret manager. Do not commit it or send it in chat.
- `PRIVILEGED_MFA_REQUIRED=true`: default is true. When enabled, unauthenticated privileged accounts can only access MFA enrollment, `/api/auth/me`, CSRF bootstrap and logout. They cannot access admin/support APIs until enrollment completes.
- `RATE_LIMIT_HASH_SECRET`: stable random secret of at least 32 characters, already required by the shared rate limiter.

Keep `MFA_ENCRYPTION_KEY` stable and backed up under controlled key-management procedures. Losing or rotating it without a planned re-encryption procedure makes existing authenticator secrets unreadable. Never log TOTP secrets, challenge tokens or submitted codes.

## Operator procedure

1. Set the encryption key in the secret manager before first deployment.
2. Deploy with `PRIVILEGED_MFA_REQUIRED=true`.
3. Each Administrator and Support account signs in with its password and is routed to `/mfa-setup.html`.
4. The operator scans the setup key into an authenticator app and confirms a current code.
5. Confirm `/api/auth/me` reports `mfaEnabled=true`, then access the relevant role console.
6. Test a new login, invalid code, expired challenge, replayed challenge and revoked session.

## Limitations / required follow-up

- No backup codes or self-service lost-authenticator recovery are implemented. Establish a documented, identity-verified operator recovery process before production use; do not add a password-only bypass.
- No FIDO2/passkey support yet.
- This is an implementation, not an independent security audit or ASVS certification.
- Admin/support MFA must be verified for every privileged account before public operations begin.
