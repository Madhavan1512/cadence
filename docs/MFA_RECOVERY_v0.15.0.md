# Privileged MFA recovery — v0.15.0

## Implemented in this release

- Email OTP recovery uses the already verified account email. A password-authenticated privileged login receives a short-lived MFA challenge; the email OTP is six digits, expires after 10 minutes, is stored as a keyed HMAC-SHA-256 digest, and is consumed once.
- Mobile OTP recovery is available only after the privileged user registers and verifies an E.164 mobile number while signed in and re-entering their password. SMS is sent through the Twilio Messages REST API adapter. A missing SMS configuration fails closed.
- Both recovery paths clear the old TOTP secret and pending secret, consume the recovery OTP, record an audit event, establish a session, and require the privileged user to enroll a new authenticator before protected privileged APIs are available.
- OTP start and verification endpoints are rate-limited by challenge and client IP. Challenges are short-lived and expired/used records are cleaned up.
- Recovery OTPs are stored as keyed HMAC-SHA-256 digests using the server-side `RATE_LIMIT_HASH_SECRET`; raw OTPs are never persisted.

## Required configuration

Email recovery requires the normal production SMTP configuration (`MAIL_ENABLED=true`, `MAIL_HOST`, credentials, and sender). Mobile recovery additionally requires `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, and `TWILIO_FROM`. Keep credentials in a secret manager, not source control. The Twilio sender must be provisioned for the destination countries and comply with local messaging rules.

## Important remaining limitation: passkeys

Passkey recovery is **not implemented in v0.15.0**. It must use a standards-compliant WebAuthn relying party, origin/RP-ID validation, challenge binding, signature/counter and user-verification checks, credential revocation, and phishing-resistant enrollment. Do not replace these checks with a browser-only credential prompt or a self-authored signature check. A production WebAuthn implementation and browser/device integration tests remain a launch blocker for this option.

## Operational caveats

- SMS delivery is an external dependency and may incur provider charges or be subject to delivery delays. Do not rely on SMS as the only recovery path.
- Email and SMS recovery are possession checks of previously verified contact channels, not a replacement for secure account provisioning. Privileged email and mobile changes require a separate high-assurance change workflow.
- The current SMS adapter is Twilio-specific; no credentials are included and mobile recovery remains unavailable until an operator configures it.
- Do not enable privileged accounts with unverified email addresses. Existing login already requires email verification.
- The release has not received a production security audit or live provider integration test.
