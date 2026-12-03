# Changelog — v0.9.0

## Commercial entitlements
- Same paid feature bundle for Monthly / 3-month / 6-month / Annual plans; the student plan uses the same paid bundle only after verification.
- Free preview limits and provisional paid defaults documented; AI model choice is independent of billing duration.
- Paid feature metadata now describes expanded planner limits rather than incorrectly claiming unlimited items.
- Pricing page explains Free vs paid capabilities and trusted browser-profile session limits.

## Workspace and device limits
- Workspace creation and browser-profile registration serialize per account using a database row lock so simultaneous requests cannot bypass the configured quota.
- Password reset revokes both Spring JDBC sessions and registered trusted browser-profile sessions.
- Device controls describe trusted browser profiles, not physical device identification. Password-confirmed reset supports account recovery.
- Free routine editor remains usable at quota; new routine creation is blocked at the limit.

## AI
- Device recommendation now treats memory as a coarse estimate and prefers the larger model only when at least 8 GB is reported and WebGPU is present. Low-memory/no-WebGPU conditions receive a cautious recommendation.
- Friendly model presets keep upstream model identifiers, licences and runtime credits visible.

## Security, verification and brand
- Added CodeQL v4 workflow and Dependabot for Maven/npm/GitHub Actions.
- Added ASVS 5.0 Level 2 target roadmap, student verification design, AI attribution policy, brand candidate screening and public-launch blocker list.
- Student pricing remains disabled until provider coverage, approval, callbacks and integration tests are complete.
- Brand name remains unselected; Cadence is an internal codename only.

## Not completed
- No MFA for Support/Admin yet.
- CSP remains Report-Only.
- Student provider integration is not implemented.
- Full Maven/PostgreSQL and browser E2E not verified in this execution environment.
- No repository push, staging deployment or production launch has occurred.
