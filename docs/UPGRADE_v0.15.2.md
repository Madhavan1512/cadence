# Upgrade to Cadence v0.15.2 without losing local data

The v0.15.2 release ZIP intentionally does not contain `.env.local`. Keep your existing local environment file and PostgreSQL volume.

1. Stop the frontend and backend PowerShell windows with `Ctrl+C`.
2. In your existing v0.15.1 project folder, run:
   `docker compose --env-file .env.local down`
   Do not add `-v`.
3. Extract the v0.15.2 ZIP into a temporary folder.
4. Copy the contents of the extracted `Cadence_SaaS_Foundation_v0.15.2` folder into your existing v0.15.1 project directory, allowing project files to be replaced. Do not delete or replace `.env.local`.
5. Confirm the `VERSION` file now contains `0.15.2`.
6. From that same existing project directory, run:
   `powershell -ExecutionPolicy Bypass -File .\scripts\start-local-windows.ps1`

The project directory path remains unchanged, so Docker Compose continues using the existing project name and named PostgreSQL volume. The updated Compose file rebinds PostgreSQL and Mailpit to loopback-only host ports.

After startup, check:
- API health: `http://localhost:8081/api/health`
- Website: `http://localhost:8080`
- Mailpit: `http://localhost:8025`

The release ZIP excludes `.env.local`; do not copy that file into a public repository or another ZIP. Never run `docker compose down -v` for this upgrade.


## v0.16.0 update

The v0.16.0 package applies Flyway V16 automatically on backend startup. It adds only the privileged MFA backup-code table and index; it does not reset or delete existing workspace data. Keep the existing `.env.local` file and PostgreSQL volume. The configured `RATE_LIMIT_HASH_SECRET` must remain stable while any generated MFA backup codes or outstanding recovery OTPs need to remain valid.
