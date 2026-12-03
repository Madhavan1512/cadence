# Release review — v0.15.0

## Scope
Adds verified-email OTP and verified-mobile OTP recovery for Administrator and Support MFA. Existing TOTP remains the primary sign-in factor. Passkey recovery is documented as a follow-on implementation and is not represented as complete.

## Security properties implemented
- Password authentication still occurs before the MFA challenge is issued.
- Recovery OTPs are delivered only to pre-verified contact channels.
- OTPs expire after 10 minutes, are stored as keyed HMAC-SHA-256 digests at rest, are rate-limited, and are atomically consumed once.
- Successful recovery clears the old authenticator and forces re-enrollment before privileged APIs can be used.
- Recovery actions are audit logged.
- Mobile channel is fail-closed until Twilio credentials are configured.

## Verification status
Passed in this environment: 17/17 frontend planner tests; frontend structure and local-link checks; backend contract check with 13 ordered migrations; plan catalogue consistency; Java plan catalogue smoke check; JavaScript syntax checks; POM XML and application YAML parsing; ZIP integrity. Maven/Spring compilation and JUnit execution were not run because Maven is unavailable. PostgreSQL migration execution was not run because Docker is unavailable. Real SMTP/Twilio delivery, browser end-to-end recovery, and independent security review remain unverified. Passkey recovery remains outstanding. No production deployment or security certification is claimed.

## Release gates still open
1. Full Maven test suite and PostgreSQL Flyway integration tests.
2. Browser tests for email/mobile recovery, replay, expiry, incorrect codes, throttling, session rotation, and forced TOTP re-enrollment.
3. Configure and verify production SMTP and Twilio credentials; test delivery and provider failure handling.
4. Implement and independently test WebAuthn passkey registration, authentication, recovery, revocation, and lost-passkey handling.
5. Independent security review / penetration test before production use.
