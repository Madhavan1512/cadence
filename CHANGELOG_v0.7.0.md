# Cadence SaaS Foundation v0.7.0

## Added
- Authenticated daily planner with date navigation, start/end times, category, priority and once/daily/weekdays/weekly recurrence.
- Per-date completion tracking for recurring routines; older routine records remain readable.
- Schedule-overlap detection including nested conflicts, plus explicit overnight-task validation (overnight tasks remain unsupported).
- Routine Lab preview modes (balanced, focus, earlier start, evening) with explicit Apply/Discard and day-specific schedule overrides.
- Habit check-ins tracked by date, daily/weekday/weekly schedules and consecutive due-day streaks.
- Functional Subjects, Projects, Movement and Family/Life Admin collections with add, complete and delete operations.
- Local insights calculated from routines, goals, habits and Life Mix targets/logs.
- Shareable Routine Pack JSON export/import, intentionally excluding journal entries, Life Mix time logs, account identity and billing data.
- Automated Node unit tests for date handling, recurrence, per-day check-ins, habit streaks, schedule conflicts and Routine Lab output.
- PostgreSQL-backed backend startup/workspace-isolation integration test wired into GitHub Actions using a PostgreSQL service.

## Changed
- Frontend navigation now exposes My Modules and Insights.
- Workspace date heading is generated from the user's local date.
- CI runs all browser-module syntax checks and the planner unit test suite before the backend job.
- Backend CI now provisions PostgreSQL and supplies test-only environment variables before running Maven tests.

## Verification in the authoring environment
- Eight planner unit tests pass.
- All frontend JavaScript modules and Cloudflare Worker pass Node syntax checks.
- Frontend structure/link checks and backend contract checks pass.
- POM XML, Spring configuration YAML and GitHub Actions YAML parse.
- Subscription lifecycle Java domain classes compile under Java 21 and pass a smoke test.

## Not verified here
- Full Maven compile/test and Spring context startup: Maven is unavailable in the authoring environment.
- PostgreSQL migration execution and workspace integration test: PostgreSQL/Docker is unavailable here. The integration test is now configured to run in CI.
- Full browser automation, real payment gateway, SMTP delivery, AI model download/inference and cloud deployment remain external/runtime gates.
