# Commercial model — v0.12.0 proposal

All prices and entitlements below are revised premium-positioning proposals only; they have not been owner-approved or activated. The higher prices are intended to fund deeper product capability, operational costs and stronger support; willingness-to-pay must be tested before launch. Do not activate public checkout until the owner approves them and payment-provider plan IDs exactly match.

| Product | Price | Billing | Workspaces | Browser profiles | Routines | Goals | Habits | Life Mix categories | Additional features |
|---|---:|---|---:|---:|---:|---:|---:|---:|---|
| Free Preview | ₹0 | Forever | 1 | 1 | 5 | 3 | 5 | 3 | Basic insights, specialist previews, no Routine Lab, data export, local AI choice |
| Essential Monthly | ₹249 | Monthly | 2 | 2 | 50 | 25 | 25 | 10 | All modules, Routine Lab Balance/Focus |
| Essential Annual | ₹1,999 | Annual | 3 | 3 | 100 | 40 | 50 | 15 | All modules, all Routine Lab modes |
| Plus Monthly | ₹399 | Monthly | 4 | 3 | 200 | 100 | 100 | 25 | Essential features plus advanced seven-day insights |
| Plus Annual | ₹3,199 | Annual | 5 | 4 | 300 | 150 | 150 | 40 | Plus features with larger caps |
| Pro Monthly | ₹699 | Monthly | 8 | 4 | 500 | 250 | 250 | 60 | Plus features plus cross-workspace insights |
| Pro Annual | ₹5,599 | Annual | 10 | 5 | 1,000 | 500 | 500 | 100 | Pro features with maximum current caps |
| Student Annual | ₹1,499 | Annual | 3 | 3 | 100 | 40 | 50 | 15 | Essential Annual; only verified currently enrolled higher-education students aged 18+; disabled pending provider integration |

## Commercial rationale and cautions
- Monthly and annual products deliberately have different caps. Annual plans deliver a commitment bonus within each tier.
- Essential is intended as an accessible entry point; Plus is the central offer; Pro is positioned for users managing several parallel workspaces. Revised proposed pricing: Essential ₹249/month or ₹1,999/year; Plus ₹399/month or ₹3,199/year; Pro ₹699/month or ₹5,599/year; verified adult student Essential-equivalent ₹1,499/year.
- India reference points observed 2 December 2026: Todoist Pro ₹330/month and ₹3,165/year; TickTick Premium ₹269/month and ₹2,599/year. Essential is below these examples; Plus is above these benchmark prices; Pro is a higher-priced premium tier and needs materially greater perceived value plus willingness-to-pay validation. These are competitor observations, not proof of demand.
- Annual savings are approximately 33% for Essential, 33% for Plus and 33% for Pro versus twelve monthly payments at the same tier. Student Annual is proposed at approximately 25% below Essential Annual and remains gated behind adult/current-enrolment verification.
- AI model choice is not a paid-tier feature. The device/browser capability, memory, storage and user preference determine whether a model can run.
- Browser profile counts are soft account security/session controls, not physical-device tracking. Avoid fingerprinting.
- Workspace/content caps must never delete or corrupt existing customer data on downgrade. Preserve read/export/delete access and prevent new records beyond limits.
- Student price must stay unavailable until current enrolment and 18+ verification are confirmed by an approved provider route and recorded with consent.


## Checkout activation control

The server-side checkout endpoint is hard-disabled by default with `BILLING_CHECKOUT_ENABLED=false`. No live charge can be initiated until the owner explicitly enables checkout after approving every SKU and completing the payment-provider sandbox/release checklist.
