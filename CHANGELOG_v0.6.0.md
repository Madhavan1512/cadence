# v0.6.0 — account-backed SaaS foundation

- Expanded the modular frontend and Spring Boot API foundation.
- Added account registration gates, POST-based email verification, password reset and persistent-session invalidation.
- Added workspace import/export and quota enforcement.
- Added support-ticket participation, support assignment, admin subscription/payment report endpoints.
- Added abandoned checkout cleanup and improved signed/idempotent webhook processing.
- Added same-origin Cloudflare Worker API proxy, legal draft pages and deployment blockers.
- Kept production registration disabled by default and brand/canonical hostname unresolved.
- Persisted one-time trial eligibility across downgrades and blocked repeated trial use for the same account.
- Added workspace section-shape and record-count validation, and allowed existing over-quota data to remain editable/deletable after downgrade.
- Made unmatched webhook lifecycle events return a retryable 503 instead of recording them as already processed.
- Updated browser AI runtime to the latest stable Transformers.js 4.3.2 and added WASM runtime caching.

