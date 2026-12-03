# Security roadmap and production gate — v0.9.0

## Security target
Target OWASP Application Security Verification Standard (ASVS) 5.0.0 Level 2 for the production SaaS. This is a target checklist, not a certification or claim that Cadence currently meets Level 2. Conduct a formal verification by an independent security professional before accepting real customer data/payments.

## Controls present in the current source
- BCrypt password hashing (work factor 12).
- Random one-time email/password tokens stored as hashes, with expiry and single use.
- Email verification before login.
- Session ID rotation at login; HttpOnly/SameSite cookie settings; CSRF token handling.
- Role-based backend route restrictions and authenticated owner-scoped workspace records.
- Separate Support / Admin routes and no support access to customer journals/payment instruments in the designed API.
- HMAC-protected database rate-limit identifiers for sensitive auth and checkout operations.
- Razorpay webhook signature check and event-id deduplication foundations.
- Browser-profile session token hashes and user-managed session revocation/reset.
- Per-account row locking around workspace and browser-profile quota checks to reduce concurrent-request quota races.
- Password reset revokes both Spring JDBC sessions and trusted browser-profile registrations.
- Data exports remain available after plan downgrade.
- Content Security Policy is currently Report-Only to avoid breaking the browser AI model runtime while policy is tested.

## Release blockers (must close before public commercial launch)
1. **MFA for Administrator and Support.** Enforce TOTP/WebAuthn MFA at login; require re-authentication for role changes, refunds, payment exports, account deletion and security settings.
2. **Enforce a restrictive CSP.** Inventory the exact model CDN/worker/WASM requirements, move avoidable inline scripts/styles to external assets or hashes/nonces, test, then move from Report-Only to enforcement.
3. **Full backend runtime tests.** Compile and run the full Spring Boot app against PostgreSQL; test Flyway from empty DB and upgrade from previous released schema.
4. **Authorization / tenant isolation.** Automated cross-tenant IDOR tests for every workspace, export/import, ticket and admin endpoint; test role escalation and disabled account revocation.
5. **Session security.** Distributed session store before multiple replicas; test CSRF, fixation, logout, concurrent sessions, device reset, expiry and stolen-cookie response.
6. **Billing security.** Verify raw-body webhook signatures; event replay/idempotency; plan ID/amount/frequency mapping; delayed/out-of-order notifications; checkout CSRF and duplicate checkout. Reconcile provider state after webhook processing.
7. **Infrastructure.** HTTPS only, secure cookie, secrets manager, DB private network, encrypted backups, point-in-time recovery, restore drills, WAF/rate limits, log redaction, alerting and incident response.
8. **Supply chain.** Dependabot, CodeQL, secret scanning, dependency vulnerability scanning, pinned/reviewed CI actions, artifact provenance and release SBOM.
9. **Privacy and legal.** Data inventory, purpose limitation, consent records, data retention/deletion, export, support/grievance process, subprocessors, breach response and privacy counsel review for India DPDP and target markets. Do not enrol minors without a properly approved child-consent design.
10. **Independent review.** DAST/penetration test and ASVS L2 evidence review; close critical/high findings before production.

## CI security automation added
- Dependabot configuration for Maven, npm and GitHub Actions.
- CodeQL scans for Java and JavaScript/TypeScript.
These are detection tools, not substitutes for manual review or runtime testing.

## Status at v0.9.0
**Not production-ready / not security-certified.** Maven/PostgreSQL integration and browser E2E have not been successfully run in this execution environment. Staff MFA is not implemented. CSP remains Report-Only. No independent penetration test has been conducted.
