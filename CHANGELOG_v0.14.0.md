# v0.14.0 — privileged account security

- Added TOTP MFA for Administrator and Support accounts.
- Added AES-256-GCM encrypted MFA secret storage and one-time, hashed, five-minute login challenges.
- Added rate-limited enrollment, confirmation, disable and login challenge endpoints.
- Added configurable mandatory MFA enforcement for privileged API access (enabled by default).
- Added MFA setup and login challenge user flows.
- Added Flyway migration V11 and operational/security release documentation.
- Preserved India-first INR/Razorpay sandbox policy, existing prices and capacity limits; checkout remains disabled by default.
