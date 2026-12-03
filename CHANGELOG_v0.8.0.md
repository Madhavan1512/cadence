# Changelog — v0.8.0

## Added
- Workspace Composer templates for Balanced, Student, Professional and Job Seeker profiles.
- Enabled-module selection and Light/Dark/System appearance.
- Goal milestones with optional due dates and completion-derived progress.
- Routine editing with overlap validation and cancel-edit support.
- Personalised dashboard shortcuts, daily schedule, goal progress, habit check-ins and Life Mix totals.
- Overnight routine support, recurrence end dates and skipped occurrences.
- Seven-day routine/habit consistency chart and Life Mix weekly target-vs-actual chart.
- AI shortcuts with opt-in workspace context; AI output remains advisory.
- Weekly progress calculation with deterministic local-date logic and tests.
- Playwright browser mock E2E suite wired into GitHub Actions.

## Changed
- Corrected Insights duration calculations to include overnight routines.
- Updated feature matrix, AI design, implementation status, README and release gates.
- CI now installs PyYAML before backend source-contract checks.
- Project version updated to 0.8.0.

## Validation
- 16 Node tests pass.
- Frontend JavaScript syntax, Python syntax, frontend structure/link and backend source-contract checks pass.
- Maven/PostgreSQL and Playwright browser tests remain unverified locally; see `docs/TESTING_AND_RELEASE_GATE_v0.8.0.md`.
