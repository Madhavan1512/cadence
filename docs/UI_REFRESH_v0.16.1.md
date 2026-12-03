# Premium UI refresh (v0.16.1-compatible)

## Current working-tree status

The overlay has been applied to the latest extracted working tree while preserving its support-ticket and workspace-import fixes. Its stylesheet is linked from all 13 public HTML pages. No backend code, migration, plan catalogue, price, capacity limit, or workspace record was changed by the overlay. The original v0.16.0 archive has not been rebuilt with the combined updates.

After applying the overlay, the current tree passed all 20 frontend tests, the frontend structure check, the dedicated UI refresh check, the HTML links check, the backend source-contract check, and the plan catalogue check. The 33 Maven tests had passed on this backend before the UI-only overlay; backend files were not changed by it.

Browser verification confirmed the refreshed login screen loads the stylesheet, light/dark palettes resolve to their expected colors, and the page has no horizontal overflow at 1440px and 390px viewports. The signed-in workspace sections still need a user-side visual check after signing back in.

## What changed

This is a front-end-only visual refresh designed to layer over the v0.16.0-compatible project tree without replacing backend code, database migrations, plan catalogue data, prices, capacity limits or existing workspace records.

- Replaces the muted sage/grey emphasis with a higher-contrast royal-blue and teal design system.
- Defines semantic success, warning and danger colors for clearer feedback.
- Refreshes application navigation, active states, dashboard panels, statistic cards, planner rows, forms, tables, pricing cards and public/auth pages.
- Adds explicit light and dark palette values. The existing account theme preference continues to control the application theme.
- Improves keyboard focus visibility and control sizing, and respects reduced-motion preferences.
- Wraps existing app/admin navigation glyphs so they can be styled consistently without changing navigation actions or labels.

## Applying the patch to the latest working folder

1. Make a copy of the current project folder as a rollback point. Do not stop/remove the database volume and do not run `docker compose down -v`.
2. Extract `Cadence_UI_Refresh_Patch.zip` into the root of the current project folder, preserving the folder structure and allowing the listed front-end files to be updated.
3. Confirm `frontend/public/assets/premium-theme.css` exists and that the HTML pages load it after `app-extra.css`.
4. Refresh the browser with `Ctrl+F5`. The theme is CSS-only; no database migration is required.
5. Check desktop and mobile layouts in both Light and Dark settings, especially the planner, Routine Lab, goals, habits, settings/import-export and admin pages.

The patch contains only the UI stylesheet, HTML stylesheet references/nav icon wrappers, a UI validation script, its CI invocation and this document. It does not include `.env.local`, databases, logs, build output, or a replacement application archive.

## Verification performed for this overlay

- Original uploaded archive's frontend Node suite: 17/17 passed.
- Existing frontend structure, HTML link, backend source-contract and plan-catalogue checks passed after applying the overlay.
- CSS parser check and the dedicated `scripts/check_ui_refresh.py` pass.
- Maven/Spring tests were not run in this packaging environment because Maven is not installed. No Java or database code was changed by this patch.
- The integrated working-tree browser check supersedes the original package's unavailable screenshot check for the login page only; review planner, Routine Lab, goals, habits, settings/import-export, and admin pages while signed in.

## Source limitation

The uploaded ZIP identifies itself as v0.16.0 and its frontend suite contains 17 tests. The supplied local-evaluation status described a newer extracted working tree with 20 frontend tests and additional support-ticket/import fixes, but those newer source changes are not present in this archive. This patch is intentionally limited to UI files so it can be overlaid on that newer working tree without rolling those fixes back.
