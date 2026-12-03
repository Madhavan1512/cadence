# Deployment and operating model

## Architecture
Cloudflare Static Assets/Workers serves `frontend/public`. Spring Boot + PostgreSQL run on a Java host with durable storage and a single active scheduler initially. Keep frontend and API same-site where possible (`/api` reverse proxy) so HttpOnly session and CSRF cookies work with simple SameSite=Lax.

Before proceeding, follow [`OWNER_SETUP_CHECKLIST.md`](OWNER_SETUP_CHECKLIST.md) for the exact provider, email, secrets and release-gate work.

## Environment variables
See `.env.example`. Production must set `COOKIE_SECURE=true`, real DB credentials, `APP_PUBLIC_URL`, `CORS_ALLOWED_ORIGINS`, SMTP, Razorpay key ID/secret/webhook secret and merchant-specific plan IDs. Use provider secret storage, not a committed `.env`.

## Staging release sequence
1. Run backend migrations against an empty staging PostgreSQL database.
2. Configure SMTP and create a bootstrap admin account.
3. Configure Razorpay test plans and webhook URL; use test keys.
4. Test registration -> email verification -> login -> paid trial checkout -> `subscription.authenticated` webhook -> trial period -> first charge -> ACTIVE.
5. Test payment failure -> PAST_DUE/export grace -> Free, provider cancellation and data export.
6. Verify role restrictions with customer/support/admin test users and test cross-account document access attempts.
7. Run accessibility, browser matrix, load, dependency and security testing.
8. Configure backups and verify restoration; add alerts for webhook failures, scheduler failures and email delivery.

## Production release
Production must use a paid/appropriate Java runtime and managed PostgreSQL. Do not rely on free compute that sleeps or a free database with short expiry for paid customer data. Configure separate staging and production environments, HTTPS, monitoring, rollback and incident contacts.

Cloudflare's free `workers.dev` URL can host the static site preview, but a public subscription SaaS requires a stable API and database service; free static hosting does not make that whole stack free. A custom domain is optional for the first test environment, but recommended for public business launch and SEO.
