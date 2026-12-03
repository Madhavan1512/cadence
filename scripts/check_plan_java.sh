#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
TMP="$(mktemp -d)"
trap 'rm -rf "$TMP"' EXIT
cd "$ROOT"
javac -d "$TMP" \
  backend/src/main/java/com/cadence/app/subscriptions/SubscriptionPlan.java \
  backend/src/main/java/com/cadence/app/subscriptions/SubscriptionStatus.java \
  backend/src/main/java/com/cadence/app/subscriptions/SubscriptionLifecycle.java \
  backend/src/main/java/com/cadence/app/billing/PlanCatalog.java \
  backend/src/main/java/com/cadence/app/billing/PlanEntitlements.java \
  backend/src/main/java/com/cadence/app/security/Totp.java \
  backend/src/main/java/com/cadence/app/security/BackupCodeSupport.java
cat > "$TMP/PlanCatalogSmoke.java" <<'JAVA'
import com.cadence.app.billing.PlanCatalog;
import com.cadence.app.billing.PlanEntitlements;
import com.cadence.app.subscriptions.SubscriptionPlan;
import com.cadence.app.subscriptions.SubscriptionStatus;

public class PlanCatalogSmoke {
    public static void main(String[] args) {
        var free = PlanEntitlements.forPlan(SubscriptionPlan.FREE, SubscriptionStatus.FREE);
        check(free.get("maxWorkspaces").equals(1), "Free workspace cap");
        check(free.get("maxActiveDevices").equals(1), "Free browser profile cap");
        check(Boolean.FALSE.equals(free.get("fullModules")), "Free module preview");
        check(Boolean.TRUE.equals(free.get("dataExport")), "Free export remains enabled");

        check(PlanCatalog.get(SubscriptionPlan.ESSENTIAL_ANNUAL).maxWorkspaces() > PlanCatalog.get(SubscriptionPlan.ESSENTIAL_MONTHLY).maxWorkspaces(), "Essential annual capacity bonus");
        check(PlanCatalog.get(SubscriptionPlan.PLUS_ANNUAL).maxActiveDevices() > PlanCatalog.get(SubscriptionPlan.PLUS_MONTHLY).maxActiveDevices(), "Plus annual browser profile bonus");
        check(PlanCatalog.get(SubscriptionPlan.PRO_ANNUAL).maxRoutines() > PlanCatalog.get(SubscriptionPlan.PRO_MONTHLY).maxRoutines(), "Pro annual routine bonus");

        var plus = PlanEntitlements.forPlan(SubscriptionPlan.PLUS_MONTHLY, SubscriptionStatus.ACTIVE);
        var pro = PlanEntitlements.forPlan(SubscriptionPlan.PRO_ANNUAL, SubscriptionStatus.ACTIVE);
        check(Boolean.TRUE.equals(plus.get("advancedInsights")), "Plus advanced insights");
        check(plus.get("insightHistoryDays").equals(7), "Plus Monthly seven-day history");
        check(PlanEntitlements.forPlan(SubscriptionPlan.PLUS_ANNUAL, SubscriptionStatus.ACTIVE).get("insightHistoryDays").equals(30), "Plus Annual thirty-day history");
        check(PlanEntitlements.forPlan(SubscriptionPlan.PRO_MONTHLY, SubscriptionStatus.ACTIVE).get("insightHistoryDays").equals(30), "Pro Monthly thirty-day history");
        check(pro.get("insightHistoryDays").equals(90), "Pro Annual ninety-day history");
        check(Boolean.TRUE.equals(pro.get("crossWorkspaceInsights")), "Pro cross-workspace insights");
        check(Boolean.TRUE.equals(pro.get("aiModelChoiceIndependentOfPlan")), "AI choice independent of plan");

        var pending = PlanEntitlements.forPlan(SubscriptionPlan.PRO_ANNUAL, SubscriptionStatus.PENDING_SETUP);
        check(pending.get("maxWorkspaces").equals(1), "Pending setup does not unlock paid entitlements");
        check(PlanCatalog.publicCatalogue().size() == 8, "Public catalogue product count");
        String backup = com.cadence.app.security.BackupCodeSupport.generate(new java.security.SecureRandom());
        check(com.cadence.app.security.BackupCodeSupport.isValid(backup), "MFA backup-code format");
        byte[] pepper = new byte[32]; java.util.Arrays.fill(pepper, (byte) 9);
        String digest = com.cadence.app.security.BackupCodeSupport.digest(backup, pepper);
        check(digest.length() == 64, "MFA backup-code digest");
        check(!digest.equals(com.cadence.app.security.BackupCodeSupport.digest(backup, new byte[32])), "MFA backup-code pepper binding");
        System.out.println("Java plan catalogue, entitlements and MFA backup-code smoke checks passed.");
    }

    private static void check(boolean condition, String label) {
        if (!condition) throw new AssertionError(label);
    }
}
JAVA
javac -cp "$TMP" -d "$TMP" "$TMP/PlanCatalogSmoke.java"
java -cp "$TMP" PlanCatalogSmoke
