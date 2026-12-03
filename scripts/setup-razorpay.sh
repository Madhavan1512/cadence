#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
ENV_FILE="${1:-$ROOT/.env.prod}"

if [[ ! -f "$ENV_FILE" ]]; then
  cp "$ROOT/.env.example" "$ENV_FILE"
  echo "Created $ENV_FILE from .env.example"
fi

read -r -p "Enter Razorpay Key ID (rzp_test_... or rzp_live_...): " KEY_ID
read -r -s -p "Enter Razorpay Key Secret (hidden): " KEY_SECRET; echo
read -r -s -p "Enter Razorpay Webhook Secret (leave blank to generate): " WEBHOOK_SECRET; echo
if [[ -z "$WEBHOOK_SECRET" ]]; then
  WEBHOOK_SECRET="$(openssl rand -hex 32)"
  echo "Generated Webhook Secret (save this in Razorpay Webhooks): $WEBHOOK_SECRET"
fi

python3 - "$ENV_FILE" "$KEY_ID" "$KEY_SECRET" "$WEBHOOK_SECRET" <<'PY'
import base64, json, sys, urllib.request
env_path, key_id, key_secret, webhook_secret = sys.argv[1:5]
auth = base64.b64encode(f"{key_id}:{key_secret}".encode()).decode()
headers = {"Authorization": f"Basic {auth}", "Content-Type": "application/json", "User-Agent": "Cadence-Setup/1.0"}

def api(method, path, payload=None):
    data = json.dumps(payload).encode() if payload is not None else None
    req = urllib.request.Request(f"https://api.razorpay.com/v1{path}", data=data, headers=headers, method=method)
    with urllib.request.urlopen(req, timeout=20) as resp:
        return json.loads(resp.read().decode())

existing = api("GET", "/plans?count=100").get("items", [])
specs = [
    ("RAZORPAY_PLAN_ESSENTIAL_MONTHLY", "Cadence Essential Monthly", 24900, "monthly", 1),
    ("RAZORPAY_PLAN_ESSENTIAL_ANNUAL",  "Cadence Essential Annual",  199900, "yearly", 1),
    ("RAZORPAY_PLAN_PLUS_MONTHLY",      "Cadence Plus Monthly",      39900, "monthly", 1),
    ("RAZORPAY_PLAN_PLUS_ANNUAL",       "Cadence Plus Annual",       319900, "yearly", 1),
    ("RAZORPAY_PLAN_PRO_MONTHLY",       "Cadence Pro Monthly",       69900, "monthly", 1),
    ("RAZORPAY_PLAN_PRO_ANNUAL",        "Cadence Pro Annual",        559900, "yearly", 1),
]
updates = {
    "RAZORPAY_KEY_ID": key_id,
    "RAZORPAY_KEY_SECRET": key_secret,
    "RAZORPAY_WEBHOOK_SECRET": webhook_secret,
    "BILLING_CHECKOUT_ENABLED": "true",
}
for env_key, name, amount, period, interval in specs:
    match = next((p for p in existing if p.get("period") == period and int(p.get("interval", 0)) == interval
                  and p.get("item", {}).get("currency") == "INR" and int(p.get("item", {}).get("amount", -1)) == amount
                  and p.get("item", {}).get("name") == name), None)
    if match:
        updates[env_key] = match["id"]
        print(f"Reused {name}: {match['id']}")
    else:
        created = api("POST", "/plans", {"period": period, "interval": interval, "item": {"name": name, "amount": amount, "currency": "INR", "description": f"{name} subscription"}})
        updates[env_key] = created["id"]
        print(f"Created {name}: {created['id']}")

with open(env_path, "r", encoding="utf-8") as f:
    lines = f.read().splitlines()
out, seen = [], set()
for line in lines:
    k = line.split("=", 1)[0] if "=" in line else ""
    if k in updates:
        out.append(f"{k}={updates[k]}")
        seen.add(k)
    else:
        out.append(line)
for k, v in updates.items():
    if k not in seen:
        out.append(f"{k}={v}")
with open(env_path, "w", encoding="utf-8") as f:
    f.write("\n".join(out) + "\n")
print(f"Updated {env_path}")
PY
