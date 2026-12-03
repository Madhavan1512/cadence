# Windows local development and page testing

The static preview is not the complete application. `frontend/public` can be served by Python, but account, login, workspace, billing and support features call the Spring Boot API on port 8081 and require PostgreSQL. Opening HTML files directly or starting only the Python server is insufficient.

## Prerequisites

- Windows 10/11, PowerShell
- Java 21
- Maven 3.9+
- Docker Desktop with Docker Compose
- Python 3.10+
- Node.js 20+ is recommended for frontend tests

## Start the complete local stack

1. Extract the source ZIP to a normal folder, for example `C:\Users\<you>\Documents\Cadence`.
2. Open PowerShell in the project root (the folder containing `README.md`).
3. Run:

   ```powershell
   powershell -ExecutionPolicy Bypass -File .\scripts\start-local-windows.ps1
   ```

4. The launcher creates `.env.local` from `.env.local.example`, generates local-only secrets, starts PostgreSQL, opens a backend terminal and a frontend terminal, waits for `/api/health`, and opens `http://localhost:8080/index.html`.
5. Local registration is enabled. Email delivery is intentionally disabled; verification links, password-reset links and OTPs are logged in the backend terminal. This is a local-only convenience and must never be used as production mail delivery.
6. Razorpay checkout and Twilio SMS remain disabled. Do not use real customer information.

## Useful local addresses

- Public site: http://localhost:8080/index.html
- Login: http://localhost:8080/login.html
- Registration: http://localhost:8080/register.html
- Customer workspace: http://localhost:8080/app.html
- Admin: http://localhost:8080/admin.html
- Support: http://localhost:8080/support.html
- API health: http://localhost:8081/api/health
- API docs are not exposed by default.

## If the page loads but actions fail

- Confirm `http://localhost:8081/api/health` returns JSON with `status: ok`.
- Check the backend terminal for Maven compilation, database connection, Flyway migration or port errors.
- Check that Docker Desktop is running and PostgreSQL is healthy: `docker compose --env-file .env.local ps`.
- Keep the frontend at `localhost:8080`; do not open the HTML file with `file://`.
- Use the same hostname consistently (`localhost`, not a mixture of `localhost` and `127.0.0.1`) to avoid cookie/CORS confusion.
- For a fresh local database only, stop the stack and remove its data volume with care. `docker compose --env-file .env.local down -v` permanently deletes local Cadence test data.

## Run frontend checks

```powershell
node --test frontend/tests/*.test.mjs
python scripts/check_frontend.py
python scripts/check_links.py
python scripts/check_backend_contract.py
python scripts/check_plan_catalog.py
```

## Stop

Stop the backend and frontend terminals with Ctrl+C, then run from the project root:

```powershell
docker compose --env-file .env.local down
```

Keep `.env.local` private. It is ignored by Git and contains local secrets. Never copy local development secrets into production.
