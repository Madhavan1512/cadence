# Cadence Production VPS Deployment

This bundle deploys Cadence on a single Linux VPS (Docker + PostgreSQL 17 + Spring Boot + Caddy automatic HTTPS) on the **same origin** so `HttpOnly` sessions, `CADENCE_DEVICE`, CSRF tokens, and WebAuthn passkeys work seamlessly over HTTPS.

## 1. Prerequisites on the server
- Ubuntu 24.04 / Debian 12 VPS with at least 2 vCPU, 2 GB RAM, 40 GB SSD.
- Firewall (`ufw`) allowing only ports `22/tcp`, `80/tcp`, and `443/tcp`.
- DNS `A` record pointing `CADENCE_DOMAIN` (e.g. `app.yourdomain.com`) to the server IP.
- Docker Engine and Docker Compose plugin installed.

## 2. Configure secrets
1. Copy `.env.example` to `.env.prod` (never commit `.env.prod`).
2. Set `CADENCE_DOMAIN`, `APP_PUBLIC_URL=https://<domain>`, `APP_API_URL=https://<domain>`, `CORS_ALLOWED_ORIGINS=https://<domain>`, `COOKIE_SECURE=true`.
3. Generate 32-byte secrets:
   - `RATE_LIMIT_HASH_SECRET`: `openssl rand -hex 32`
   - `MFA_ENCRYPTION_KEY`: `openssl rand -base64 32`
4. Set `DB_PASSWORD`, SMTP settings (`MAIL_HOST`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM`), and `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD`.
5. Keep `BILLING_CHECKOUT_ENABLED=false` and `PUBLIC_REGISTRATION_ENABLED=false` for initial staging smoke tests; enable only after Razorpay sandbox checks pass.

## 3. Launch & verify
```bash
docker compose --env-file .env.prod -f docker-compose.prod.yml up -d --build
curl -fsS https://$CADENCE_DOMAIN/api/health
```
After verifying HTTPS, sign in as your bootstrap admin, complete TOTP MFA setup (`/mfa-setup.html`), and inspect **Audit & readiness** in `/admin.html`.

## 4. Automated backups & restore drills
Schedule `./scripts/backup-postgres.sh` daily via cron and regularly run `./scripts/restore-drill.sh <dump-file>` against a disposable container to verify recovery time and data integrity.
