from pathlib import Path
import json
import re

ROOT = Path(__file__).resolve().parents[1]
catalog = json.loads((ROOT / "frontend/public/assets/plan-catalog.json").read_text())
assert catalog["catalogVersion"] == 3, "Plan catalogue version must be incremented for v0.13."
assert catalog["status"] == "proposed_not_activated", "Prices/caps are not active checkout terms."
assert catalog["currency"] == "INR"
items = {p["code"]: p for p in catalog["plans"]}
expected_codes = {
    "FREE", "ESSENTIAL_MONTHLY", "ESSENTIAL_ANNUAL", "PLUS_MONTHLY",
    "PLUS_ANNUAL", "PRO_MONTHLY", "PRO_ANNUAL", "STUDENT_ESSENTIAL_ANNUAL"
}
assert set(items) == expected_codes

numeric_fields = (
    "pricePaise", "billingMonths", "maxWorkspaces", "maxActiveDevices",
    "maxRoutines", "maxGoals", "maxHabits", "maxLifeMixCategories", "insightHistoryDays"
)
for code, plan in items.items():
    assert plan["pricePaise"] == plan["priceInr"] * 100, f"Price mismatch in JSON for {code}"
    assert plan["currency"] == "INR"
    assert plan["maxWorkspaces"] >= 1 and plan["maxActiveDevices"] >= 1
    assert plan["insightHistoryDays"] in (0, 7, 30, 90), f"Unexpected insight history for {code}"
    assert bool(plan["advancedInsights"]) == (plan["insightHistoryDays"] > 0), f"Advanced insight flag/history mismatch for {code}"

# Annual plans must provide higher caps than the monthly SKU in the same tier.
for tier in ("ESSENTIAL", "PLUS", "PRO"):
    monthly, annual = items[f"{tier}_MONTHLY"], items[f"{tier}_ANNUAL"]
    for cap in ("maxWorkspaces", "maxActiveDevices", "maxRoutines", "maxGoals", "maxHabits", "maxLifeMixCategories"):
        assert annual[cap] > monthly[cap], f"{tier} Annual must exceed Monthly for {cap}"

# Annual Plus/Pro also provide longer useful progress history, not only extra capacity.
assert items["PLUS_MONTHLY"]["insightHistoryDays"] == 7
assert items["PLUS_ANNUAL"]["insightHistoryDays"] == 30
assert items["PRO_MONTHLY"]["insightHistoryDays"] == 30
assert items["PRO_ANNUAL"]["insightHistoryDays"] == 90
assert items["FREE"]["insightHistoryDays"] == 0
assert items["STUDENT_ESSENTIAL_ANNUAL"]["studentOnly"] is True

# Compare every public numeric entitlement against Java's PlanSpec source.
java = (ROOT / "backend/src/main/java/com/cadence/app/billing/PlanCatalog.java").read_text()
for code, plan in items.items():
    pattern = (
        rf'm\.put\(SubscriptionPlan\.{code},\s*spec\(SubscriptionPlan\.{code},'
        rf'"[^"]+","[^"]+","[^"]+",(\d+),(\d+),(\d+),(\d+),(\d+),(\d+),(\d+),(\d+),(\d+)'
    )
    match = re.search(pattern, java)
    assert match, f"Missing or unparseable Java PlanSpec for {code}"
    java_values = list(map(int, match.groups()))
    json_values = [
        plan["pricePaise"], plan["billingMonths"], plan["maxWorkspaces"],
        plan["maxActiveDevices"], plan["maxRoutines"], plan["maxGoals"],
        plan["maxHabits"], plan["maxLifeMixCategories"], plan["insightHistoryDays"]
    ]
    assert java_values == json_values, f"Java/JSON plan mismatch for {code}: {java_values} != {json_values}"

html = (ROOT / "frontend/public/index.html").read_text()
price_cards = {
    "ESSENTIAL_MONTHLY": ("Essential Monthly", "₹249"),
    "ESSENTIAL_ANNUAL": ("Essential Annual", "₹1,999"),
    "PLUS_MONTHLY": ("Plus Monthly", "₹399"),
    "PLUS_ANNUAL": ("Plus Annual", "₹3,199"),
    "PRO_MONTHLY": ("Pro Monthly", "₹699"),
    "PRO_ANNUAL": ("Pro Annual", "₹5,599"),
    "STUDENT_ESSENTIAL_ANNUAL": ("Student Annual", "₹1,499"),
}
for code, (name, display_price) in price_cards.items():
    start = html.find(f"<h3>{name}</h3>")
    assert start >= 0, f"Missing pricing card {name}"
    window = html[start:start+220]
    assert display_price in window, f"Displayed price mismatch for {name}"

# Keep feature-history copy in the cards aligned with the actual entitlement window.
card_history = {
    "Plus Monthly": "seven-day",
    "Plus Annual": "30-day",
    "Pro Monthly": "30-day",
    "Pro Annual": "90-day",
}
for name, expected_history in card_history.items():
    start = html.find(f"<h3>{name}</h3>")
    end = html.find("</article>", start)
    card = html[start:end]
    assert expected_history in card, f"Feature history text mismatch for {name}: expected {expected_history}"
    for wrong in set(card_history.values()) - {expected_history}:
        assert wrong not in card, f"Unexpected {wrong} history text in {name}"

# Check the accessible capacity table contains every plan and every account/workspace cap exactly.
assert 'class="plan-comparison-table"' in html, "Public plan comparison table is missing"
assert "per account" in html and "per workspace" in html
assert "not physical-device fingerprinting" in html
for code, plan in items.items():
    row_start = html.find(f'<tr data-plan="{code}">')
    assert row_start >= 0, f"Capacity comparison row missing for {code}"
    row_end = html.find("</tr>", row_start)
    row = html[row_start:row_end]
    expected = [
        str(plan["maxWorkspaces"]), str(plan["maxActiveDevices"]),
        f'{plan["maxRoutines"]:,}', f'{plan["maxGoals"]:,}',
        f'{plan["maxHabits"]:,}', str(plan["maxLifeMixCategories"])
    ]
    for value in expected:
        assert f">{value}<" in row, f"Capacity {value} missing from public row for {code}"
    history = str(plan["insightHistoryDays"]) if plan["advancedInsights"] else "—"
    assert f">{history}<" in row, f"Insight history missing from public row for {code}"

register = (ROOT / "frontend/public/register.html").read_text()
for slug, label in (
    ("essential-monthly", "Essential Monthly — ₹249/month"),
    ("essential-annual", "Essential Annual — ₹1,999/year"),
    ("plus-monthly", "Plus Monthly — ₹399/month"),
    ("plus-annual", "Plus Annual — ₹3,199/year"),
    ("pro-monthly", "Pro Monthly — ₹699/month"),
    ("pro-annual", "Pro Annual — ₹5,599/year")
):
    assert f'value="{slug}">{label}' in register, f"Registration price mismatch for {slug}"

app = (ROOT / "frontend/public/assets/app.js").read_text()
for plan in ("Essential Monthly — ₹249", "Essential Annual — ₹1,999", "Plus Monthly — ₹399",
             "Plus Annual — ₹3,199", "Pro Monthly — ₹699", "Pro Annual — ₹5,599"):
    assert plan in app, f"Billing picker price mismatch for {plan}"
assert "entitlements.insightHistoryDays" in app, "UI does not display its server-enforced history window"
management = (ROOT / "backend/src/main/java/com/cadence/app/workspace/WorkspaceManagementController.java").read_text()
assert 'entitlements.get("insightHistoryDays")' in management and 'for(int offset=historyDays-1' in management
print(f"Plan catalogue consistency passed: {len(items)} plans; all nine Java/JSON caps and prices; public comparison table; registration and billing parity.")
