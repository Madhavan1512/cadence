# Cadence v0.16.0 refreshed local evaluation status

**Status date:** 2026-12-03  
**Decision:** Ready for local product evaluation; not ready for public production hosting.

## What this working tree is

This is the extracted v0.16.0 source with post-package support/import fixes and the v0.16.1-compatible UI refresh overlay applied. It is a refreshed local working tree, **not an officially tagged v0.16.1 release**. The original v0.16.0 ZIP has not been rebuilt or re-verified with these changes.

The UI overlay changes presentation only. No database migration, plan catalogue, price, capacity limit, backend behavior, or workspace record was changed by it. See [UI refresh details](./UI_REFRESH_v0.16.1.md).

## Work completed, in order

### 1. Release and backend test setup

- Verified the original package: its 17 frontend tests, four static/source checks, Java 21 smoke checks, ZIP integrity, and secret-exclusion checks passed.
- Maven initially stopped at compilation because inline Java text blocks in `RoutineLabEntitlementGuardTest.java` were malformed. Corrected the test source.
- Ran the Maven/JUnit suite against a disposable PostgreSQL test instance with test-only configuration. The final suite passed **33/33 tests**. The temporary test database/container was removed; the live evaluation database was not used for those tests.
- Started Docker Desktop and confirmed the local API, frontend, PostgreSQL and Mailpit could run together.

### 2. Fresh local evaluation environment

- The Windows launcher created/used the local-only `.env.local` and started the v0.16.0 evaluation environment.
- Kept the fresh v0.16 database separate from the existing v0.15.1 database:
  - `cadence_saas_foundation_v0160_cadence_pgdata`
  - `cadence_saas_foundation_v0151_cadence_pgdata`
- Both volumes remain present. No `docker compose down -v` command was run.
- Fixed the Mailpit Compose health check: `/health` returned 404, so it now checks `/api/v1/info`.

### 3. Product and regression testing

Ordinary-user testing covered Free registration and email verification through Mailpit, login, workspace template application, planner conflict handling/completion, goals and milestones, habits, Life Mix targets/logging, insights, local-AI device check, journal, theme settings, support, export/import, plan/module gating, and the account-deletion confirmation flow. Account deletion was cancelled; the evaluation account was not intentionally deleted.

That testing found and fixed:

- **Support ticket submission:** the handler read `event.currentTarget` after an `await`, when it was no longer safe to use. It now captures the form before awaiting the request.
- **Workspace/account export import:** the importer now recognizes account exports, selects the current workspace by ID or unique name (or uses the sole workspace), and rejects ambiguous exports or files without supported sections instead of silently succeeding.
- **Free-plan module preservation:** unchanged existing module data can be imported, but changes to paid modules remain gated.
- **Backend validation:** imports with no supported workspace sections are rejected.

Browser retests confirmed support ticket creation succeeds, account export/import succeeds, and ambiguous/unsupported imports display clear errors. Regression tests cover the import and entitlement behavior.

### 4. UI refresh integration

Applied the overlay from `Cadence_UI_Refresh_Patch` to the latest full source tree without replacing the support/import fixes:

- Added the royal-blue/teal semantic palette, separate success/warning/error colors, light/dark theme tokens, focus styling, and responsive presentation.
- Linked `premium-theme.css` from all 13 public HTML pages and added the app/admin navigation icon styling hooks.
- Added `scripts/check_ui_refresh.py`, included it in CI, and documented the overlay in the README and UI refresh notes.
- The overlay itself did not change backend Java, migrations, prices, plan limits, or persisted workspace data.

### 5. Restart and current runtime

- Stopped the old frontend and API processes, then restarted the refreshed source tree and local Compose services without removing volumes.
- Frontend: `http://localhost:8080`
- API health: `http://localhost:8081/api/health`
- Mailpit: `http://localhost:8025`
- PostgreSQL and Mailpit report healthy; frontend, stylesheet, API health endpoint, and Mailpit API respond successfully.
- Restarting the API invalidated the browser's prior session. Sign in again to continue testing; persisted workspace data remains in the same v0.16 database volume. Mailpit is a temporary local inbox, so messages may be cleared when its process restarts.

## Latest verification

- Frontend Node suite: **20/20 passed**.
- Five current Python checks passed: frontend structure, UI/CSS and theme links, local HTML links, backend source contracts, and plan catalogue consistency.
- Maven/JUnit suite: **33/33 passed** on the backend before the UI-only overlay. No backend files changed after that run.
- Java 21 plan/entitlement/backup-code smoke checks passed in the previous validation.
- Browser verification of the refreshed login page confirmed the stylesheet loads, light and dark palette values resolve, and there is no horizontal overflow at 1440px or 390px viewport widths.
- The signed-in app sections were tested before the final API restart, but the **new styling still needs visual review while signed in**, especially planner, Routine Lab, goals, habits, settings/import-export, and admin pages.

The original ZIP's package-integrity and secret-exclusion checks do **not** certify a new combined archive. No new release ZIP has been built yet.

## Remaining before production

- Review the refreshed signed-in app pages in Light and Dark modes on desktop and mobile.
- Build and verify a new combined release archive before distributing this refreshed tree.
- Complete WebAuthn/passkey support and move CSP from report-only after staged browser testing.
- Certify Razorpay sandbox flows with the merchant account and configured plan IDs; checkout remains disabled by default.
- Select and configure an approved student-verification provider.
- Complete independent penetration testing, production email/SMS setup, legal/operator review, production monitoring, managed hosting, and a backup/restore drill.

Use the local Windows launcher to start the stack:

```powershell
powershell -ExecutionPolicy Bypass -File .\scripts\start-local-windows.ps1
```

Keep `.env.local` private and preserve the database volumes. Never use `docker compose down -v` for this evaluation.

Related records: [Phase 1–4 evaluation](./PHASE1_TO_PHASE4_EVALUATION.md), [v0.16.0 release review](./RELEASE_REVIEW_v0.16.0.md), and [database-preserving upgrade guide](./UPGRADE_v0.16.0.md).
