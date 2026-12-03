# Public-launch blockers — v0.9.0

## P0 — no public paid signup until all pass
- Full Maven/Spring compile and boot against PostgreSQL.
- Run Flyway migrations from empty schema and prior v0.8/v0.7 data; verify legacy workspace migration.
- Integration tests for authentication, CSRF, email verify/reset, sessions, account deletion, workspace quotas, cross-tenant access and staff role separation.
- Staff MFA implemented and enforced (not implemented in this source snapshot).
- Payment gateway test-mode verification of the 30-day authorisation, first-charge date, subscription pause/cancel, refund, failure, webhook signature, duplicate/replay/out-of-order event and 24-hour export grace downgrade.
- Production mail sending with verified sending domain (SPF/DKIM/DMARC) and recovery message tests.
- Restrictive enforced CSP; HTTPS; secrets manager; backups and restore exercise; WAF/rate limits; logs/alerts.
- Independent security review / penetration test.
- India and target-market privacy/consumer/tax/legal review.
- Confirm brand and domain clearance.
- Real browser tests on desktop, Android, iOS/Safari and accessible keyboard/screen-reader paths.

## P1 — launch quality
- Complete onboarding and template migration, routine exceptions/holidays, robust reminders, calendar integration and specialist modules.
- Device/model benchmark matrix and model download integrity/storage UX.
- Support notifications and business/admin analytics.
- GST/tax invoices, refunds and settlement reconciliation.
- SEO canonical URLs, sitemap, robots, Open Graph, structured data, content pages and search-console setup.

## Additional commercial policy checks
- Confirm the provisional paid limits (10 workspaces and 5 trusted browser profiles) and the exact Free teaser caps before publishing a final plan comparison.
- Explain that a “device” is a trusted browser profile/session and not a physical-device fingerprint.
- Student verification remains disabled until SheerID programme scope or DigiLocker/NAD verifier access is approved and tested; institutional email alone is not sufficient.
- Keep the final brand unselected until official exact/phonetic trademark and registrar-level domain checks plus counsel review are complete.

## Infrastructure currently unavailable in this build session
No private repository was created, no Cloudflare project was connected, no production URL was configured, no live payment provider keys or bank settlement information were entered, and no live email domain exists. Those are owner-controlled integrations and are not simulated in this source package.
