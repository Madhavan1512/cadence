from pathlib import Path
import re
import yaml

ROOT = Path(__file__).resolve().parents[1]
JAVA = ROOT / "backend/src/main/java/com/cadence/app"
CONFIG = yaml.safe_load((ROOT / "backend/src/main/resources/application.yml").read_text())

required_files = [
    "auth/AuthController.java", "auth/AuthService.java", "auth/RequestRateLimiter.java",
    "config/SecurityConfig.java", "workspace/WorkspaceController.java",
    "subscriptions/SubscriptionSweep.java", "billing/BillingController.java",
    "billing/RazorpayWebhookController.java", "admin/AdminController.java",
    "support/SupportController.java", "support/TicketController.java", "security/MfaService.java", "security/MfaController.java", "security/MfaEnforcementFilter.java",
]
for rel in required_files:
    assert (JAVA / rel).is_file(), f"Missing backend component: {rel}"

migrations = list((ROOT / "backend/src/main/resources/db/migration").glob("V*__*.sql"))
versions = sorted(int(re.match(r"V(\d+)__", p.name).group(1)) for p in migrations)
assert len(versions) == len(set(versions)), f"Duplicate Flyway migration version: {versions}"
assert versions == list(range(1, len(versions) + 1)), f"Flyway migration sequence is not contiguous: {versions}"
assert versions[-1] >= 16, "Privileged MFA recovery migrations are missing"

security = (JAVA / "config/SecurityConfig.java").read_text()
assert 'requestMatchers("/api/admin/**").hasRole("ADMIN")' in security
assert 'requestMatchers("/api/support/**").hasAnyRole("SUPPORT","ADMIN")' in security
assert 'ignoringRequestMatchers("/api/webhooks/**")' in security
assert str(CONFIG["app"]["public-registration-enabled"]).endswith(":false}")
assert CONFIG["app"]["billing"]["checkout-enabled"] == "${BILLING_CHECKOUT_ENABLED:false}"

entitlements = (JAVA / "billing/PlanEntitlements.java").read_text()
catalog = (JAVA / "billing/PlanCatalog.java").read_text()
for expected in ("forPlan", "maxWorkspaces", "maxActiveDevices", "crossWorkspaceInsights", "aiModelChoiceIndependentOfPlan"):
    assert expected in entitlements, f"Missing commercial entitlement rule: {expected}"
for expected in ("ESSENTIAL_MONTHLY", "ESSENTIAL_ANNUAL", "PLUS_MONTHLY", "PLUS_ANNUAL", "PRO_MONTHLY", "PRO_ANNUAL", "STUDENT_ESSENTIAL_ANNUAL"):
    assert expected in catalog, f"Missing plan catalogue entry: {expected}"

workspace = (JAVA / "workspace/WorkspaceController.java").read_text()
assert '@GetMapping("/export")' in workspace and '@PostMapping("/import")' in workspace
assert "enforcePlanQuota(user, section, sectionData)" in workspace and "PlanEntitlements.forPlan" in workspace

billing = (JAVA / "billing/BillingController.java").read_text()
assert 'Duration.ofDays(paid?30:14)' in billing
assert "billing-checkout" in billing and "Duration.ofMinutes(15)" in billing
webhook = (JAVA / "billing/RazorpayWebhookController.java").read_text()
assert "HmacSHA256" in webhook and "MessageDigest.isEqual" in webhook
assert "providerCurrentEnd(root)" in webhook
assert "return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).build()" in webhook
assert webhook.index("if (sub==null) return false;") < webhook.index("insert into payment_event")
assert "getTrialUsedAt()" in (JAVA / "billing/BillingController.java").read_text()
assert "adult_18plus_verified_at is not null" in (JAVA / "billing/BillingController.java").read_text()
assert "current_enrollment_verified_at is not null" in (JAVA / "billing/BillingController.java").read_text()
assert "consent_recorded_at is not null" in (JAVA / "billing/BillingController.java").read_text()
assert "AccountRole.CUSTOMER" in (JAVA / "billing/StudentVerificationController.java").read_text()
assert "AccountRole.CUSTOMER" in (JAVA / "billing/BillingController.java").read_text()
assert "pg_try_advisory_xact_lock" in (JAVA / "subscriptions/SubscriptionSweep.java").read_text()
assert "restrictToFreeDeviceAllowance" in (JAVA / "subscriptions/SubscriptionSweep.java").read_text()
assert "upgradeSuggestion" in (JAVA / "billing/BillingController.java").read_text()
assert (JAVA / "billing/StudentVerificationController.java").is_file()
assert (ROOT / "backend/src/main/resources/db/migration/V10__student_age_and_current_enrollment_gates.sql").is_file()
assert 'provider_plan_ref' in (ROOT / "backend/src/main/resources/db/migration/V9__tiered_subscription_catalog.sql").read_text()
assert 'PlanEntitlements.forPlan' in (JAVA / "workspace/WorkspaceManagementController.java").read_text()
assert "trial_used_at" in (ROOT / "backend/src/main/resources/db/migration/V7__one_time_trial_tracking.sql").read_text()
assert "requestedCount>limit&&requestedCount>existingCount" in (JAVA / "workspace/WorkspaceController.java").read_text()
workspace_service = (JAVA / "workspace/WorkspaceService.java").read_text()
assert "validateSectionShape(section,data)" in workspace_service
assert "select id from app_user where id=? for update" in workspace_service, "Workspace quota creation must serialize per account"
device_service = (JAVA / "devices/DeviceSessionService.java").read_text()
assert "select id from app_user where id=? for update" in device_service, "Browser-profile limit must serialize per account"
auth_service = (JAVA / "auth/AuthService.java").read_text()
assert "update user_device_session set revoked_at=now() where user_id=? and revoked_at is null" in auth_service, "Password reset must revoke browser-profile sessions"
assert 'section+" must be a JSON array."' in workspace_service
assert '"Life Mix "+key+" must be a JSON array."' in workspace_service

rate_limit = (JAVA / "auth/RequestRateLimiter.java").read_text()
assert "HmacSHA256" in rate_limit
assert "RATE_LIMIT_HASH_SECRET" in (ROOT / ".env.example").read_text()

assert not any("@CrossOrigin(\"*\")" in p.read_text() for p in JAVA.rglob("*.java"))
management = (JAVA / "workspace/WorkspaceManagementController.java").read_text()
assert 'cross-workspace-insights' in management and 'crossWorkspaceInsights' in management
assert 'advanced-insights' in management and 'advancedInsights' in management
assert 'RoutineLabEntitlementGuard.hasDisallowedChanges' in management
assert 'RoutineLabEntitlementGuard.hasDisallowedChanges' in workspace
assert (JAVA / "workspace/RoutineLabEntitlementGuard.java").is_file()
assert 'allowedModes.contains(mode)' in (JAVA / "workspace/RoutineLabEntitlementGuard.java").read_text()
assert (ROOT / "backend/src/test/java/com/cadence/app/workspace/RoutineLabEntitlementGuardTest.java").is_file()
assert 'entitlements.get("insightHistoryDays")' in management and 'for(int offset=historyDays-1' in management, "Advanced insight history must be derived from verified plan entitlements"
plan_entitlements = (JAVA / "billing/PlanEntitlements.java").read_text()
assert 'map.put("insightHistoryDays", selected.insightHistoryDays())' in plan_entitlements
legacy_workspace = (JAVA / "workspace/WorkspaceController.java").read_text()
assert 'PlanEntitlements.forPlan' in legacy_workspace and 'maxRoutines' in legacy_workspace

assert 'crossWorkspaceInsights' in management and 'cross-workspace-insights' in management
assert 'RoutineLabEntitlementGuard.hasDisallowedChanges' in workspace

frontend_app = (ROOT / "frontend/public/assets/app.js").read_text()
assert "api(`/api/workspaces/advanced-insights?" in frontend_app
assert "api(`/api/workspaces/cross-workspace-insights?" in frontend_app
assert "routineLabDraft.mode" in frontend_app

# Checkout must remain opt-in until the owner approves the catalogue and completes provider testing.
billing_controller = (ROOT / "backend/src/main/java/com/cadence/app/billing/BillingController.java").read_text()
application_yml = (ROOT / "backend/src/main/resources/application.yml").read_text()
env_example = (ROOT / ".env.example").read_text()
assert 'app.billing.checkout-enabled:false' in billing_controller
assert 'if(!checkoutEnabled)' in billing_controller
assert 'checkout-enabled: ${BILLING_CHECKOUT_ENABLED:false}' in application_yml
assert 'BILLING_CHECKOUT_ENABLED=false' in env_example

print(f"Backend contract checks passed: {len(required_files)} components, {len(migrations)} ordered migrations, role/auth/billing/export checks.")

# Privileged-account MFA must be implemented, rate-limited and configurable as a mandatory production gate.
mfa_service = (JAVA / "security/MfaService.java").read_text()
mfa_filter = (JAVA / "security/MfaEnforcementFilter.java").read_text()
mfa_controller = (JAVA / "security/MfaController.java").read_text()
assert "AES/GCM/NoPadding" in mfa_service and "createLoginChallenge" in mfa_service
assert "mfa_login_challenge" in mfa_service and "expires_at>now()" in mfa_service
assert "PRIVILEGED_MFA_REQUIRED" in (ROOT / ".env.example").read_text()
assert "MFA_ENCRYPTION_KEY" in (ROOT / ".env.example").read_text()
assert "auth.authenticate(actor.getName(),body.password())" in mfa_controller
assert "SC_FORBIDDEN" in mfa_filter and "ROLE_ADMIN" in mfa_filter and "ROLE_SUPPORT" in mfa_filter
assert (ROOT / "backend/src/main/resources/db/migration/V11__privileged_account_mfa.sql").is_file()
assert (ROOT / "backend/src/main/resources/db/migration/V12__privileged_mfa_email_recovery.sql").is_file()
assert (ROOT / "backend/src/main/resources/db/migration/V13__privileged_mobile_recovery_contact.sql").is_file()
assert "completeEmailRecovery" in mfa_service and "completeMobileRecovery" in mfa_service
assert "hashOtp(code)" in mfa_service and "HmacSHA256" in mfa_service
assert "Twilio" in (JAVA / "auth/SmsDeliveryService.java").read_text()
assert '"/api/auth/login/mfa"' in security and '"/api/auth/login/mfa/recovery/**"' in security
assert "mfa_recovery_challenge" in mfa_service and "channel" in mfa_service
assert "PRIVILEGED_MFA_RECOVERED_BY_" in mfa_service
assert "phone_verified_at" in (ROOT / "backend/src/main/resources/db/migration/V13__privileged_mobile_recovery_contact.sql").read_text()

# Local-only infrastructure must bind to loopback, not all host interfaces.
compose_text = (ROOT / "docker-compose.yml").read_text()
assert '"127.0.0.1:5432:5432"' in compose_text
assert '"127.0.0.1:1025:1025"' in compose_text
assert '"127.0.0.1:8025:8025"' in compose_text

# Privileged MFA backup codes are one-time, HMAC-protected and rate limited.
mfa_backup = (JAVA / "security/MfaService.java").read_text()
mfa_controller = (JAVA / "security/MfaController.java").read_text()
auth_controller = (JAVA / "auth/AuthController.java").read_text()
assert "mfa_backup_code" in mfa_backup and "BackupCodeSupport.digest" in mfa_backup
assert "used_at is null" in mfa_backup and "PRIVILEGED_MFA_BACKUP_CODE_USED" in mfa_backup
assert "generateBackupCodes" in mfa_controller and "mfa-backup-codes" in mfa_controller
assert "completeBackupCodeLogin" in auth_controller and '"/login/mfa/recovery/backup"' in auth_controller
assert (ROOT / "backend/src/main/resources/db/migration/V16__privileged_mfa_backup_codes.sql").is_file()
