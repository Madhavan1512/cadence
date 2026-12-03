#!/usr/bin/env python3
"""Validate the premium UI refresh stylesheet and all public HTML references."""
from pathlib import Path
import re
import sys

try:
    import tinycss2
except ImportError as exc:
    raise SystemExit("Install tinycss2 to run this check: python -m pip install tinycss2") from exc

ROOT = Path(__file__).resolve().parents[1]
PUBLIC = ROOT / "frontend" / "public"
CSS = PUBLIC / "assets" / "premium-theme.css"


def fail(message: str) -> None:
    print(f"UI refresh check failed: {message}", file=sys.stderr)
    raise SystemExit(1)

if not CSS.is_file():
    fail("premium-theme.css is missing")

stylesheet = CSS.read_text(encoding="utf-8")
parsed = tinycss2.parse_stylesheet(stylesheet, skip_comments=True, skip_whitespace=True)
errors = [item for item in parsed if item.type == "error"]
if errors:
    fail("premium-theme.css contains CSS syntax errors: " + "; ".join(e.message for e in errors))

if stylesheet.count("{") != stylesheet.count("}"):
    fail("premium-theme.css has unbalanced braces")

html_files = sorted(PUBLIC.glob("*.html"))
missing = [p.name for p in html_files if "styles.css" in p.read_text(encoding="utf-8") and 'href="/assets/premium-theme.css"' not in p.read_text(encoding="utf-8")]
if missing:
    fail("premium theme is not linked from: " + ", ".join(missing))

required_tokens = ["--accent:", "--teal:", "--success:", "--warning:", "--danger:", ':root[data-theme="dark"]']
for token in required_tokens:
    if token not in stylesheet:
        fail(f"required palette/theme token is missing: {token}")

print(f"UI refresh checks passed: CSS parses, light/dark tokens present, and {len(html_files)} HTML pages checked.")
