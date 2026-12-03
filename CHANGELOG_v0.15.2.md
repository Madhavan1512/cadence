# v0.15.2 — Security regression and release hygiene

- Centralized Routine Lab entitlement enforcement in one shared server-side guard used by both legacy and multi-workspace API paths.
- Added focused regression tests for ID-less routine payloads, new overrides, allowed modes, unsupported modes, blank modes and grandfathered unchanged overrides.
- Added a release ZIP builder that excludes local environment files, private keys, local databases, logs, build outputs and dependency directories.
- Added a release archive hygiene check and wired it into CI.
- Preserved local Mailpit setup and existing dashboard/sidebar improvements from the supplied working tree.

This release is a local development/security-hardening increment. It does not enable public registration, billing or production deployment. Passkey/WebAuthn recovery remains a separate implementation gate and has not been represented as complete.
