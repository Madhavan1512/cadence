# Owner setup checklist — private staging to public release

This codebase is prepared for integration, but it cannot be made live without the owner-controlled accounts and approvals below. Do not paste secrets into source files, email, chat or GitHub commits.

## 1. Brand and public origin

- Select and legally clear the final brand. `Cadence` is an internal working codename only.
- For an initial preview, use the Cloudflare-assigned `workers.dev` hostname; a paid custom domain is not required for that stage.
- Once the exact HTTPS origin is known, run `python scripts/set_public_origin.py --origin https://YOUR-HOST.workers.dev` to write the canonical URL, Open Graph URL and `sitemap.xml`.
- Submit the sitemap in Google Search Console and Bing Webmaster Tools after public launch. Search indexing is not guaranteed and takes time.
- Complete the draft Terms and Privacy Notice with the actual operator identity, contact details, grievance process, retention and refund/cancellation terms before enabling public registration.

## 2. Private GitHub repository

- Create a new **private** repository in the owner's GitHub account.
- Push this source tree without `.env`, database dumps, production keys, AI model binaries or user data.
- Protect the default branch and require the GitHub Actions checks before merge.
- Store all deployment secrets in Cloudflare/hosting secret stores, not GitHub plaintext files.

## 3. API host and PostgreSQL

- Provision a Java 21-compatible host with persistent networking, TLS, logs and monitoring.
- Provision managed PostgreSQL with automatic backups, point-in-time recovery if available, and a tested restore procedure.
- Build and run `backend/pom.xml` with Maven 3.9+; the current authoring environment could not run Maven.
- Set production environment values from `.env.example`: DB connection, `PORT`, public/API URLs, CORS origins, SMTP, bootstrap admin, `RATE_LIMIT_HASH_SECRET` and `COOKIE_SECURE=true`.
- Configure `TRUST_CF_CONNECTING_IP=true` only after direct public access to the origin is blocked and Cloudflare is the trusted ingress. Otherwise leave it false.
- Create the bootstrap administrator using a unique random password of at least 16 characters, verify access, then remove the bootstrap secrets.
- Keep `PUBLIC_REGISTRATION_ENABLED=false` until all launch gates are approved.

## 4. Email delivery

- Use a verified sending domain/address and a transactional mail provider or authenticated SMTP service.
- Configure SPF, DKIM and DMARC; verify test registration, email verification, resend and password reset.
- Set `MAIL_ENABLED=true`, `MAIL_FROM`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME` and `MAIL_PASSWORD` in secret storage.
- Never run the `local` Spring profile in production; it is the only profile allowed to print development token links to logs.

## 5. Razorpay subscriptions

In the provider dashboard, complete merchant KYC and settlement onboarding using the provider's secure interface. Enter the HDFC settlement account there; the application does not need online-banking credentials.

Create INR recurring plans whose amounts and intervals match these selected prices exactly:

- ₹149 / monthly.
- ₹349 / every 3 months.
- ₹599 / every 6 months.
- ₹799 / annually.
- ₹399 / annually for Students only after eligibility verification is designed and built; this checkout is currently disabled.

The backend verifies plan amount, INR currency and billing interval by fetching the configured plan before each checkout; mismatched plans are rejected. Create quarterly as `quarterly × 1` or `monthly × 3`, and half-year as `monthly × 6`. Annual subscriptions are bounded to 100 annual billing cycles (100 years), while shorter cycles use up to 120 cycles. Copy each plan ID into the corresponding server secret (`RAZORPAY_PLAN_MONTHLY`, `RAZORPAY_PLAN_QUARTERLY`, `RAZORPAY_PLAN_HALF_YEAR`, `RAZORPAY_PLAN_ANNUAL`). Do not create a live Student plan for this code version.

- Configure test keys and the webhook secret only in backend secret storage.
- Register the public HTTPS endpoint `/api/webhooks/razorpay` in **test mode first**.
- Select the subscription lifecycle events handled by the code: `subscription.authenticated`, `subscription.activated`, `subscription.charged`, `subscription.pending`, `subscription.halted`, `subscription.paused`, `subscription.resumed`, `subscription.cancelled`, `subscription.completed`; include `payment.failed` if available for the configured account/method.
- Test first authorisation, successful first charge, subsequent renewal, failed renewal/retry/halted, pause/resume, user cancellation, grace period and export. Verify that a browser redirect alone never unlocks paid features.
- Confirm whether Razorpay supports the exact payment methods the merchant account intends to enable. In-place subscription plan updates are payment-method-dependent; this release does not implement paid-to-paid plan switching.
- Confirm refund behaviour and implement a tested refund reconciliation process before launch. Current admin totals show gross verified charges only, not net bank settlements.

## 6. Cloudflare static frontend and API proxy

- Connect the private repository to the selected Cloudflare Workers Build project or run Wrangler from a trusted workstation.
- Deploy static assets from `frontend/public` using `wrangler.jsonc`.
- Set the Worker secret `API_ORIGIN` to the HTTPS origin of the Spring Boot backend, without exposing DB or Razorpay secrets to the Worker frontend.
- Confirm the Worker forwards cookies and CSRF headers to the backend, and the API origin is not directly exposed to untrusted Internet traffic.
- Run the canonical-origin script once the `workers.dev` hostname is known. Keep authenticated pages out of the sitemap and search index.

## 7. Launch gates

Do not enable public signup/paid traffic until all are true:

- Full Maven tests pass against the supported Java runtime.
- Flyway migrations and Hibernate validation pass on a clean staging PostgreSQL database.
- Browser end-to-end tests pass for account registration, verification, login, workspace save/load/export/import, Support and Admin roles.
- Cross-account access tests, CSRF tests, session invalidation, webhook signature/idempotency and subscription scheduler tests pass.
- Razorpay test mode passes the complete trial/renewal/failure/cancellation/refund scenarios for each payment method actually offered.
- Mail delivery and account recovery have been verified.
- AI downloads and inference are tested across supported browsers and hardware tiers; model licence, notices and model download sizes are reviewed.
- Legal pages, privacy contact, cancellation/refund wording and business operator details are approved.
- Production PostgreSQL backups, restore drill, logs, alerting, rate limits and incident response are ready.

Only then set `PUBLIC_REGISTRATION_ENABLED=true` in production secret/configuration storage.
