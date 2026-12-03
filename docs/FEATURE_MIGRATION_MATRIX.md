# Feature migration matrix — v0.8.0

The v0.8.0 authenticated customer workspace builds on the v0.7.0 account-backed architecture. This matrix separates implemented capabilities from items still requiring deeper development or external verification.

| Capability | v0.8.0 status | Notes |
|---|---|---|
| Account registration/login/session | Source implementation | Requires full Maven/PostgreSQL runtime and real email-provider verification |
| Customer, Support and Administrator roles | Source implementation | API authorization is present; independent security testing remains outstanding |
| Account-isolated workspace storage | Source implementation | PostgreSQL integration test is wired into CI but has not run in this authoring environment |
| Overview dashboard | Implemented in frontend | Personalised from workspace profile, enabled modules, daily routines, goal progress, due habits and Life Mix summary |
| Workspace Composer | Implemented in frontend | Four starting templates: Balanced, Student, Professional and Job Seeker; module selection and theme preference |
| Guided onboarding | Partial | First-run setup uses Composer; richer question-by-question onboarding and freeform natural-language setup remain |
| Custom workspace modules | Basic | Users can choose built-in modules; arbitrary user-defined modules and dashboard widget placement remain |
| Appearance preferences | Implemented in frontend | Light, dark and system settings saved to the account |
| Daily planner | Implemented in frontend | Date-specific timed activities, priorities, recurrence, end date, skipped occurrences, edit/delete and overlap detection |
| Overnight activities | Implemented in planner helpers and UI | End earlier than start means next calendar day; DST/time-zone edge cases still require tests |
| Recurring routines | Implemented in planner | Once, daily, weekdays, weekly; date exceptions and completion history |
| Routine Lab | Implemented in frontend | Balanced/focus/earlier/evening previews; explicit apply/discard; deterministic, not an optimisation engine |
| Goals and milestones | Implemented in frontend | Goal and milestone due dates, completion-derived progress; dependencies and reminders remain |
| Habits | Implemented in frontend | Date-specific check-ins, weekday/weekly recurrence, end dates and streaks |
| Seven-day consistency analytics | Implemented in frontend | Local chart calculated from due/completed routines and habits; no cross-account benchmarking |
| Life Mix | Implemented in frontend | Weekly time targets, manual logs and target-vs-actual bars; richer comparisons and forecasting remain |
| Journal | Basic | Private account-scoped entries; search, tags, rich editor and attachments remain |
| Subjects | Basic collection | Add/complete/delete; course, chapter, lesson and examination planner remain |
| Projects | Basic collection | Add/complete/delete; project milestones, task dependencies and collaboration remain |
| Movement | Basic collection | Add/complete/delete; workout programmes, metrics and injury-aware planning are not included |
| Family & life admin | Basic collection | Add/complete/delete; shared family accounts and permissions are not included |
| Local AI | Source integration | Optional Transformers.js model download, WebGPU/WASM fallback, workspace-context prompts; actual model inference/device benchmarks not run here |
| AI action safety | Implemented interaction guard | AI suggestions are presented for user review; they do not silently write workspace changes |
| Routine Pack portability | Source implementation | Excludes journal, identity, payment/subscription data and Life Mix time logs |
| Full account export/import | Backend foundation | Export/import exclude authentication secrets and payment credentials; grace-period export UI/API requires integration testing |
| Trial/subscription lifecycle | Backend foundation | 30-day one-time trial, 24-hour export grace and restricted-Free transition are modelled; provider/live webhook lifecycle not verified |
| Payments | Integration foundation | Razorpay API/webhook code requires merchant credentials, configured plan IDs and sandbox end-to-end tests |
| Support console | Source implementation | Assigned-ticket access; outbound notifications, SLA automation and detailed audit review remain |
| Admin console | Source implementation | Basic users/subscriptions/payment-event reporting; refund/tax/settlement reconciliation remains |
| SEO | Basic public pages | Canonical origin and sitemap must be generated from final approved brand/domain; production indexing and Search Console not configured |
| Cloudflare deployment | Configuration only | No Worker deployment or public hostname is configured |
| External calendar integration | Not implemented | Requires provider OAuth, user consent and conflict-safe sync |
| Push/email reminders | Partial email foundation | Email provider setup exists; reminder preferences, scheduler, push delivery and quiet hours remain |
| Multi-user/shared workspaces | Not implemented | Requires workspace membership, roles and collaboration model |

## Product guardrails

- Core scheduling, recurrence, completion summaries and Life Mix calculations are deterministic and run in the browser.
- Model inference is optional and local to the user's device. A deterministic no-model experience remains available.
- The AI does not submit workspace edits without explicit user action.
- Imports are validated server-side and cannot overwrite account identity, authentication or subscription/payment state.
- Support staff do not gain access to private customer workspace data or journal entries through support APIs.
- Student plan checkout remains disabled until an eligibility-verification and evidence-retention process is implemented.
