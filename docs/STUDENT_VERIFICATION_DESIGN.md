# Student verification design — India and international

## Recommendation
Do not use a school or university email address as the sole eligibility decision. An institutional email can be a low-confidence signal/pre-check but is not reliable proof of current enrolment across all countries and education levels. Do not grant the discount solely from a matching domain.

## Preferred verification routes
1. **SheerID for international student offers** where the contracted programme explicitly supports the customer's country, institution type, education level and age range. Support for higher education, trade programmes or school students varies by programme configuration; confirm the eligible country and sub-segment list with SheerID before publishing the offer.
2. **SheerID for India only if India and the relevant institution/education segment are enabled in our specific programme.** A generic SheerID global claim is not enough.
3. **DigiLocker/National Academic Depository (NAD) in India** for academic award verification if the record is present on NAD and Cadence has been approved as a verifier/requester. DigiLocker NAD verifier onboarding requires organisation registration via APISetu, approval/credentials and the student's consent. This verifies an academic award/credential, not universal real-time current enrolment; not every school/university record will exist on NAD.
4. **Fallback manual review** only through a contracted verification vendor or trained restricted staff flow using the minimum necessary current-enrolment document. Do not ask users to email documents to a normal support inbox.

## Age and school-student policy
Start the student plan with degree-granting higher-education students (and any additional segment SheerID confirms in writing). Do not launch a discount for school-age/minor users until age eligibility, guardian consent, child-safety controls, support handling and applicable privacy obligations have been reviewed. Avoid collecting date of birth or guardian details unless needed for a documented lawful purpose.

India's DPDP Act/Rules have phased commencement. The Gazette timeline places many Data Fiduciary obligations, including child-data requirements, in the 18-month phase from 13 November 2025 (scheduled around 13 May 2027); prepare now and obtain Indian privacy counsel review rather than treating the future date as permission to ignore child safeguards today.

## Privacy-by-design rules
- Redirect to the approved provider for identity/record consent.
- Cadence must never collect DigiLocker login credentials, Aadhaar number, OTP, UPI PIN or other authentication secrets.
- Store only provider name, opaque verification reference, programme/country identifier, status, consent timestamp, decision timestamp and validity/expiry where needed.
- Do not store raw ID scans or academic documents unless counsel and provider explicitly approve a narrowly scoped, time-limited process. Prefer provider-side document retention.
- Give a clear notice describing the verification purpose, data shared, provider, retention and appeal route.
- Keep the ₹399 Student plan disabled until provider approval, technical integration, status webhooks/callbacks, repeat-verification policy, fraud controls and tests are complete.

## Existing implementation status
The database contains a `student_verification` foundation table. There is not yet a working SheerID or DigiLocker NAD API integration, partner approval, callback verification or student checkout activation.

## Official resources
- SheerID student FAQ: https://verify.sheerid.com/student-faq/
- SheerID audience overview: https://sheerid.zendesk.com/hc/en-us/articles/26408738570779-Student-audience-overview
- DigiLocker NAD verifier: https://nad.digilocker.gov.in/Verifier
- DigiLocker NAD FAQ: https://nad.digilocker.gov.in/faq
- DigiLocker/APISetu partner portal: https://api.apisetu.gov.in/
- DPDP Rules Gazette (MeitY): https://www.meity.gov.in/static/uploads/2025/11/53450e6e5dc0bfa85ebd78686cadad39.pdf
