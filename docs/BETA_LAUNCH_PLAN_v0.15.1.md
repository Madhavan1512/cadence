# Beta launch plan — v0.15.1

## Owner decisions

- Initial audience: students, job seekers and working professionals.
- Launch sequence: private beta first, then public launch.
- Geography: India first; international expansion later.
- Initial currency/payment provider: INR and Razorpay.
- Public brand: still unapproved; Cadence remains an internal codename.
- Existing sandbox prices and capacity caps: unchanged; no checkout until approved and tested.

## Private beta cohort

Recruit a small, consent-based cohort across the three selected segments. Suggested starting range: 15–30 testers, with a mix of desktop and mobile users. This is a proposed experiment size, not a market statistic. Do not invite users until privacy, support contact and data handling are ready.

## Beta acceptance gates

1. A new tester can understand the product and create an account without assistance.
2. Email verification and password recovery work end-to-end through a real test mail provider.
3. The user can create routines, goals, habits and Life Mix entries; data persists after logout/login.
4. Users can export their data and understand account deletion/support routes.
5. Mobile and desktop layouts work on supported browsers.
6. No critical/high security findings remain; tenant isolation is tested.
7. No payment is taken during private beta unless a separately approved payment test explicitly requires it.
8. Feedback is collected with consent and triaged into defects, usability issues and feature requests.

## Beta metrics

Track activation (first routine/goal/habit created), time to first useful plan, weekly active testers, repeated weekly planning, task/routine completion, export attempts, errors and qualitative satisfaction. Do not optimise for sign-ups alone.

## Launch gates after beta

Brand/domain/legal clearance; India DPDP and consumer terms review; production hosting and managed PostgreSQL; SMTP with SPF/DKIM/DMARC; Razorpay KYC and complete sandbox lifecycle; passkeys and MFA recovery completion; independent penetration test; accessibility and load tests; backup restoration; CI/staging/rollback rehearsal; support operations; monitoring. Registration and checkout remain disabled on the public site until these gates pass.
