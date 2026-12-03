# Release review — v0.13.0

## Delivered

- Explicit eight-SKU plan comparison table on the public marketing page, with account-wide limits and per-workspace limits separated.
- Plan catalogue schema version 3 exposes `insightHistoryDays`.
- Java PlanCatalog and PlanEntitlements share the same values and server-side enforcement.
- Plus Monthly 7 days, Plus Annual 30 days, Pro Monthly 30 days and Pro Annual 90 days of advanced history; backend derives the allowed period from the subscription record.
- Long history charts aggregate into seven-day buckets in the browser to avoid a 90-row daily list.
- Java smoke test now checks all four history windows and AI model independence.
- Plan validation checks all nine numerical values across JSON and Java, plus every displayed public comparison row.
- India-first/Razorpay policy documented; previous brand leads withdrawn after similar/adjacent uses surfaced. No public name is approved.

## Not a production release

- Pricing and caps remain sandbox proposal; checkout stays disabled by default.
- Brand candidates are not trademark/domain cleared; page remains `noindex,nofollow`.
- Student offer remains disabled until adult age and current higher-education enrolment verification is provider-backed.
- Maven/Spring runtime, PostgreSQL integration, Playwright E2E, live email, Razorpay, AI device benchmarks and Cloudflare deployment require separate environments/accounts and successful end-to-end evidence.

## Test evidence available in this workspace

- Frontend structure: pass (21 required files).
- Local links/assets: pass.
- Backend source contracts: pass (11 components, 10 ordered migrations plus plan-history enforcement).
- Plan catalogue consistency: pass for eight SKUs, nine numeric values per plan, public table, registration and billing pickers.
- JDK 21 direct PlanCatalog/PlanEntitlements smoke: pass.
- Node tests: 17/17 pass.
- JavaScript/Python syntax, JSON, Maven POM XML and YAML parsing: pass.
- Full Maven/Spring runtime and PostgreSQL integration: not run (Maven/Docker unavailable).
- Chromium browser E2E: not run locally due prior administrator block; CI result still required.
