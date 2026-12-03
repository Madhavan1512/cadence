# Proposed India-first plan matrix — v0.13.0

**Prices:** retained as owner-directed sandbox prices. **Caps:** explicit proposals for review; neither prices nor caps are live until matching Razorpay test plans, user approval and release gates are complete. `BILLING_CHECKOUT_ENABLED=false` remains the default.

| SKU | Price | Workspaces / account | Trusted browser profiles / account | Routines / workspace | Goals / workspace | Habits / workspace | Life Mix categories / workspace | Advanced history | Feature set |
|---|---:|---:|---:|---:|---:|---:|---:|---:|---|
| Free Preview | ₹0 forever | 1 | 1 | 5 | 3 | 5 | 3 | — | Preview-only specialist modules; basic insights; no Routine Lab; export; local model choice |
| Essential Monthly | ₹249/month | 2 | 2 | 50 | 25 | 25 | 10 | — | All modules; Routine Lab Balance and Focus; standard insights |
| Essential Annual | ₹1,999/year | 3 | 3 | 100 | 40 | 50 | 15 | — | All modules; all four Routine Lab modes; larger annual caps |
| Plus Monthly | ₹399/month | 4 | 3 | 200 | 100 | 100 | 25 | 7 days | All modules; full Routine Lab; advanced seven-day insights |
| Plus Annual | ₹3,199/year | 5 | 4 | 300 | 150 | 150 | 40 | 30 days | Plus features; 30-day progress history; larger caps |
| Pro Monthly | ₹699/month | 8 | 4 | 500 | 250 | 250 | 60 | 30 days | Plus features; Pro cross-workspace aggregates |
| Pro Annual | ₹5,599/year | 10 | 5 | 1,000 | 500 | 500 | 100 | 90 days | Pro features; 90-day history; highest caps |
| Student Annual | ₹1,499/year | 3 | 3 | 100 | 40 | 50 | 15 | — | Essential Annual level; 18+ and current higher-education enrolment verification required; not enabled |

## How limits apply

- `Workspaces / account`: number of separate workspaces an account may create.
- `Trusted browser profiles / account`: concurrent first-party browser session slots. This is not physical hardware identification and must not use covert fingerprinting. Add a secure device revoke/reset workflow.
- `Routines`, `Goals`, `Habits`, `Life Mix categories / workspace`: each workspace receives the listed cap independently. These must be enforced server-side on create/update/import. Downgrade never deletes existing records; existing records remain exportable and may be read/edited/deleted even where new additions are blocked.

## Capability differences by plan and billing period

- Free is a limited working preview, not the full product. The page must show locked features as previews without destructive access denial to existing records.
- Essential Monthly has the core modules and two Routine Lab modes; Essential Annual unlocks all four Routine Lab modes and doubles several limits.
- Plus Monthly provides seven-day aggregate routine/habit insight history. Plus Annual provides 30 days and higher caps.
- Pro Monthly provides 30-day history plus cross-workspace aggregate insights. Pro Annual provides 90-day history and the highest caps.
- All paid plans include the same locally compatible AI model choice. Paid tier does not unlock a larger AI model; model size/speed are determined by device memory, storage, browser and hardware acceleration. Model publishers and licences remain disclosed.
- Student Annual mirrors Essential Annual limits/features and is reserved for currently enrolled higher-education students aged 18 or older. Keep student checkout disabled until approved verification is implemented.

## Price commitments

- Essential: ₹249 monthly; ₹1,999 annual.
- Plus: ₹399 monthly; ₹3,199 annual.
- Pro: ₹699 monthly; ₹5,599 annual.
- Student Annual: ₹1,499.

Keep these exact amounts for sandbox evaluation. Never show a successful purchase until a valid Razorpay test/live plan has been checked for exact amount, INR currency and billing interval. Taxes, renewal date, trial and cancellation terms must be disclosed before payment authorisation.
