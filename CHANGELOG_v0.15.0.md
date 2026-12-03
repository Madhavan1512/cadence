# v0.15.0 — privileged MFA recovery

- Added one-time email OTP recovery for privileged MFA challenges.
- Added verified mobile-number enrollment and one-time SMS OTP recovery through a Twilio REST adapter.
- Added Flyway migrations for recovery challenges and verified mobile contact state.
- Added recovery rate limits, hashed OTP storage, expiry, single-use consumption, audit events, and mandatory authenticator re-enrollment after recovery.
- Added login recovery UI and privileged account mobile verification UI.
- Passkey recovery remains explicitly deferred pending standards-compliant WebAuthn implementation.
