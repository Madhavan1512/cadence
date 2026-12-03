# Architecture decision record — v0.6.0

## Chosen stack
- Frontend: semantic HTML, CSS and vanilla JavaScript ES modules. No React requirement. Keep files/components modular; introduce a framework only if complexity, testing or team size justifies it.
- Backend: Java 21 / Spring Boot REST API.
- Database: PostgreSQL with Flyway migrations. Oracle is technically viable but not selected for the cost and operational simplicity of this early-stage SaaS.
- Hosting: private GitHub repository; Cloudflare for static frontend and edge routing; Java backend and managed PostgreSQL hosted separately. A free `workers.dev` hostname avoids buying a domain for initial testing, but production reliability and provider free-tier limits must be assessed.
- Roles: CUSTOMER, SUPPORT, ADMIN.

## Navigation
- Marketing pages: anchor links and smooth scrolling.
- Authenticated workspace: in-place view switching / app navigation, preserving URL routes and browser history when router is completed.
- Separate route surfaces: `/`, `/login`, `/register`, `/app`, `/support`, `/admin`. Route access is not secured by frontend visibility; backend authorization is mandatory.

## Service boundaries
Identity & access; workspace; routines/tasks/habits/goals; AI adapter; subscription/entitlement; payment webhook; support; admin/audit; notifications/email; export/deletion.

## Tenant isolation
Every customer-owned table must carry `owner_user_id` or a workspace reference. Repository queries must be scoped by authenticated principal. Never trust user IDs supplied by the browser. Add automated cross-tenant authorization tests before beta.

## Security controls in the v0.6.0 foundation
- Public registration is disabled by default outside the explicit local-development configuration.
- Session authentication uses HttpOnly, Secure-in-production, SameSite=Lax cookies and session ID rotation; mutating requests require CSRF tokens.
- Passwords are BCrypt-hashed; one-use email verification and reset tokens are stored as SHA-256 digests.
- Registration, login, token, reset and checkout attempts use a PostgreSQL-backed atomic rate limiter. Bucket identifiers are HMAC-derived from a server secret.
- The API enforces Customer, Support and Administrator roles. Workspace queries are always scoped to the authenticated principal; support sees assigned tickets only.
- Razorpay webhooks use HMAC verification, event idempotency and a redacted event log.

These controls are a code foundation, not a completed security certification. Full Maven tests, database integration, cross-tenant tests, dependency scanning and an independent security review remain launch gates.
