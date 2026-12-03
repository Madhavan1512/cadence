# Device and browser-profile limits

## Terminology

The service uses a long-lived random first-party `CADENCE_DEVICE` cookie to associate an authenticated browser profile with a trusted-session record. It does not identify a physical handset or laptop and is not hardware attestation. Clearing cookies, private browsing or using a different browser profile may consume another slot. Product copy must say “trusted browser profile/session”, not promise physical-device detection.

## Current proposed limits

| Plan | Active trusted browser profiles |
|---|---:|
| Free Preview | 1 |
| Essential Monthly | 2 |
| Essential Annual | 3 |
| Plus Monthly | 3 |
| Plus Annual | 4 |
| Pro Monthly | 4 |
| Pro Annual | 5 |
| Student Annual | 3 |

These limits are proposal values and are not activated for production billing. The server-side entitlement catalogue is authoritative.

## Recovery safeguards

- Users can revoke individual browser sessions and reset trusted profiles after re-authentication.
- Password reset revokes all current sessions and browser-profile tokens.
- On downgrade to Free, the most recently active browser profile is retained; other sessions are revoked. Existing account data is preserved and exportable.
- Add email security notifications for password reset, device reset and unusual sign-ins before production.

## Production caveats

The values require cross-browser and concurrent-login tests. Avoid fingerprinting, hidden tracking, or treating a cookie as proof of physical hardware. Add MFA for Support/Admin, session-revocation audit events, anomaly alerts and recovery tests before launch.
