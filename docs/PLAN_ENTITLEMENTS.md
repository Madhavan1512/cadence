# Plan entitlements — v0.11.0 proposal

The Java `PlanCatalog` is authoritative for server checks. The public JSON catalogue and pricing page are presentation copies and are covered by a consistency script. Prices are proposals only; do not create or activate live billing plans until owner approval.

| Plan | Proposed INR | Workspaces | Browser profiles | Routines | Goals | Habits | Life Mix categories | Additional entitlement |
|---|---:|---:|---:|---:|---:|---:|---:|---|
| Free Preview | ₹0 | 1 | 1 | 5 | 3 | 5 | 3 | Basic insight, module previews, no Routine Lab |
| Essential Monthly | ₹249/month | 2 | 2 | 50 | 25 | 25 | 10 | All modules; Balance/Focus Routine Lab |
| Essential Annual | ₹1,999/year | 3 | 3 | 100 | 40 | 50 | 15 | All modules and all Routine Lab modes |
| Plus Monthly | ₹399/month | 4 | 3 | 200 | 100 | 100 | 25 | Advanced insights |
| Plus Annual | ₹3,199/year | 5 | 4 | 300 | 150 | 150 | 40 | Plus features with higher caps |
| Pro Monthly | ₹699/month | 8 | 4 | 500 | 250 | 250 | 60 | Cross-workspace insights |
| Pro Annual | ₹5,599/year | 10 | 5 | 1,000 | 500 | 500 | 100 | Pro features with highest caps |
| Student Annual | ₹1,499/year | 3 | 3 | 100 | 40 | 50 | 15 | Essential Annual equivalent; 18+ current higher-ed enrolment verified |

Rules:
- Monthly and annual variants intentionally have different caps; Essential Annual also receives the full Routine Lab mode set.
- Annual billing is approximately 33% lower than paying monthly for twelve months within the same tier.
- Student Annual is a proposed 25% discount against Essential Annual and remains unavailable until a contracted provider verifies adult status, current higher-education enrolment and recorded consent.
- AI model choice is hardware-led and does not change by plan. The user receives RAM/browser/runtime guidance and may choose any compatible model.
- Free has one trusted browser profile. Paid profile caps vary from two to five. These are browser-profile sessions, not physical-device tracking.
- Downgrade never deletes records. Enforce caps on creating new items, preserve read/export/delete, and show the 24-hour export grace where applicable.
- Current active subscription plan changes are not universally automated. Razorpay's update/upgrade path varies by payment method; users may need to cancel at period end and re-authorise a new plan.
