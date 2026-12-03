# Testing and release gate — v0.7.0

## Checks that pass locally

```bash
for file in frontend/public/assets/*.js cloudflare/worker.js; do node --check "$file"; done
npm run test:planner --prefix frontend
python scripts/check_frontend.py
python scripts/check_links.py
python scripts/check_backend_contract.py
```

Java 21 subscription lifecycle domain classes were also compiled and exercised with a standalone smoke harness.

## CI integration coverage

The backend CI job now starts PostgreSQL 17, supplies a test-only environment and runs Maven tests. `DatabaseWorkspaceIntegrationTest` boots the Spring application against the migrated database and verifies that two user accounts cannot read each other's routine JSON.

This CI job has not yet run from this authoring session because Maven and Docker/PostgreSQL are not available here. A green local syntax check is not a substitute for a green CI run.

## Required before live billing

1. A successful GitHub CI run, including PostgreSQL-backed context startup and integration test.
2. Browser regression on current Chrome, Edge, Firefox and Safari on desktop and mobile.
3. Security review for authentication/session/CSRF, role isolation, file imports, support ticket access and webhooks.
4. Razorpay test-mode method authorisation, trial start, first charge, payment failure, cancellation, refund and duplicate webhook replay tests.
5. Real transactional email delivery, SPF/DKIM/DMARC, bounce and retry handling.
6. Model licensing review and hardware/browser benchmark matrix for Lite/Advanced on-device AI.
7. Legal/privacy review, final brand/domain clearance, account deletion/retention policy, backups and disaster-restore test.
8. Staging deployment with production-like secrets and TLS before opening registration.
