# Privileged MFA backup codes — v0.16.0

Administrator and Support accounts can generate ten one-time backup codes after re-entering the account password and a valid current TOTP code.

- Codes are generated from 80 bits of randomness and encoded as 16 RFC 4648 Base32 characters.
- Only HMAC-SHA-256 digests are stored. The HMAC key is derived from the configured `RATE_LIMIT_HASH_SECRET`; keep that secret stable if outstanding backup codes must remain usable.
- Each code is consumed with a conditional database update (`used_at IS NULL`), so concurrent replay attempts cannot both succeed.
- Backup-code login still requires the short-lived MFA login challenge created only after successful password authentication.
- Generating a new set deletes all previous codes. Disabling MFA or completing email/mobile recovery also deletes the set.
- Codes are returned once to the authenticated privileged account and are never retrievable from the server afterward.
- Backup codes do not replace passkeys/WebAuthn, a hardware security key, or an independently reviewed privileged-account recovery policy.

## Operator instructions

1. Sign in as an Administrator or Support account with MFA enabled.
2. Open the account security setup page (`/mfa-setup.html`).
3. In **One-time backup codes**, enter the account password and current six-digit authenticator code.
4. Save the ten displayed codes in a password manager or offline secure location. Do not store them in the same browser profile as the account session.
5. If codes are lost or exposed, generate a new set. The previous set is invalidated immediately.

Migration V16 creates the hashed one-time-code table. It is applied automatically by Flyway on the next backend startup; it does not delete or rewrite workspace data.
