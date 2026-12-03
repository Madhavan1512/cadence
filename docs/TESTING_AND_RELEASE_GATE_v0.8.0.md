# Testing and release gate — v0.8.0

## Checks passed in this authoring environment

```bash
for file in frontend/public/assets/*.js cloudflare/worker.js; do node --check "$file"; done
npm run test:planner --prefix frontend
python -m py_compile scripts/*.py
python scripts/check_frontend.py
python scripts/check_links.py
python scripts/check_backend_contract.py
```

Results: all 16 Node tests pass; all JS syntax, Python syntax, frontend structure/link and backend source-contract checks pass.

## Checks not run successfully here

- `mvn -B -ntp test -f backend/pom.xml`: Maven is not installed and the environment could not fetch Maven dependencies.
- PostgreSQL integration: Docker/PostgreSQL is not installed/available.
- `python scripts/e2e_mock.py`: Playwright/Chromium is installed, but Chromium navigation to the local server is blocked by the authoring environment with `ERR_BLOCKED_BY_ADMINISTRATOR`.

The GitHub Actions workflow now installs Python dependencies, runs the Playwright Chromium mock E2E test, and provisions PostgreSQL for Maven tests. This is only a planned automated gate until a connected repository receives the workflow and a successful run is recorded.

## Required before live billing or public customer registration

1. Push the source to a private GitHub repository and obtain a green run of all frontend/browser/backend CI jobs.
2. Provision persistent Spring Boot hosting and managed PostgreSQL with encrypted backups, tested restore, monitoring and TLS.
3. Configure production email sending, verified domain, SPF/DKIM/DMARC, bounce handling and password reset/verification.
4. Complete legal review of Terms, Privacy, subscription/renewal disclosures, cancellation/refund rules, operator and grievance details, data retention/deletion and Indian DPDP obligations.
5. Resolve final brand/domain clearance; only then generate canonical URLs and a production sitemap.
6. Complete Razorpay merchant onboarding and create/test provider plans whose amount/currency/interval match every advertised price. Run sandbox authorisation, 30-day trial, first recurring charge, payment failure, duplicate/delayed webhook, cancellation, pause/resume and refund cases.
7. Test the exact 24-hour export grace and ensure a verified payment cannot be downgraded due to a delayed/out-of-order callback. Verify export remains available after the Free transition.
8. Confirm Free quotas and student eligibility process. Student checkout remains disabled until verification exists.
9. Benchmark on-device AI on target devices, verify model licences, explain approximate download sizes and provide model removal/AI-off fallback.
10. Perform accessibility, security, dependency scanning, load, mobile-browser and data portability tests.
11. Deploy to staging first. Test same-origin cookies, CSRF, Cloudflare Worker proxy, webhook route bypass/verification and account isolation before production.
12. Enable public registration and live charges only after explicit owner approval and completion of all gates.
