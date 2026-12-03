# Security and privacy controls

## Included in v0.6.0
- Password hashing using BCrypt (work factor 12); 12–128 character passwords with uppercase, lowercase and digit requirements.
- Database-backed email verification and password-reset tokens: 256-bit random token, SHA-256 hash in PostgreSQL, expiry and one-time use.
- Email verification required before authentication.
- Spring Security HTTP sessions with HttpOnly cookie, session ID rotation after login, SameSite=Lax and CSRF cookie/header pattern for unsafe requests.
- CORS allow-list configurable through `CORS_ALLOWED_ORIGINS`.
- Role access checks for CUSTOMER workspace, SUPPORT assigned tickets and ADMIN operations.
- Workspace documents keyed by authenticated owner; no user-supplied owner ID is trusted.
- Support endpoints expose ticket metadata only; no access to journal or payment instrument records.
- Razorpay webhook signature verification and event-ID deduplication.
- Data export endpoint remains accessible regardless of plan status.
- Admin role-change operations are audited; self-role changes and demotion of the last active administrator are blocked.
- PostgreSQL-backed atomic throttles cover registration, login, email verification/resend, password reset and checkout attempts; bucket keys use a server-secret HMAC rather than storing raw email/IP identifiers; short-lived buckets are pruned hourly.
- CSP is initially delivered in Report-Only mode so browser AI/WASM/model-CDN compatibility can be tested before enforcement.

## Mandatory before production
- Configure HTTPS and `COOKIE_SECURE=true`; if frontend and API are cross-site, revisit SameSite/Secure cookies and CSRF design carefully. Prefer same-site app/API routing.
- Use an external distributed session store (e.g. Spring Session JDBC/Redis) before running multiple backend replicas; default servlet sessions are instance-local.
- Add gateway/WAF rate limits for webhook and high-volume endpoints. The database limiter covers account creation, login, verification, password-reset and checkout attempts; verify its behaviour under load. Configure a stable random `RATE_LIMIT_HASH_SECRET` of at least 32 characters in production secret storage; startup fails closed if it is absent or too short.
- Configure SMTP provider, SPF/DKIM/DMARC, delivery monitoring and anti-abuse controls.
- Add MFA for SUPPORT and ADMIN; require Admin provisioning by an owner-controlled process.
- Review auth response headers, CSP and cross-origin policy with final domains. The current CSP is Report-Only and must be tested, narrowed, then enforced before launch.
- Add consent and retention review, audit log review, security alerts, backup encryption and restore drills. Self-service account deletion exists but legal retention and refund handling still require review.
- Add integration tests for CSRF, session fixation, cross-tenant IDOR, disabled accounts, role escalation, duplicate webhook, webhook tampering and subscription sweeper.
- Perform independent penetration test / security review and payment provider sandbox certification.

Never store card PAN/CVV, UPI PIN, OTP, bank password or raw authentication material. Merchant settlement account details belong only in the payment provider's secure onboarding dashboard.
