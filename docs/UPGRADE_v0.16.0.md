# Upgrade existing Windows project to v0.16.0

This upgrade preserves the existing local PostgreSQL volume and `.env.local` configuration. It applies Flyway V16 automatically when the backend next starts.

1. Close the frontend and stop the backend process.
2. From the existing v0.15.2 project folder, run `docker compose --env-file .env.local down`. **Do not add `-v`.**
3. Extract `Cadence_SaaS_Foundation_v0.16.0.zip` to a temporary folder.
4. Copy the extracted project contents over the existing v0.15.2 project folder. Keep the existing `.env.local` file; do not replace it with a template.
5. Confirm `VERSION` reads `0.16.0` and `backend/pom.xml` reads `0.16.0-SNAPSHOT`.
6. From the existing project folder, run `powershell -ExecutionPolicy Bypass -File .\scripts\start-local-windows.ps1`.
7. Once the services start, run `mvn -B -ntp test -f backend/pom.xml` from the project root.
8. Open the local application and verify your existing account/workspaces. If you administer/support the service, visit `/mfa-setup.html` to generate one-time backup codes after TOTP is enabled.

Keep the same project folder path so Docker Compose continues to use the same project identity and named database volume. Flyway V16 adds a new table/index only. The migration does not drop, truncate or rewrite workspace records.

Keep `RATE_LIMIT_HASH_SECRET` stable: changing it invalidates outstanding recovery OTP and backup-code hashes. Never rotate `MFA_ENCRYPTION_KEY` without re-enrolling or re-encrypting existing TOTP secrets. Continue to keep `.env.local` out of source-control and shared ZIP uploads.
