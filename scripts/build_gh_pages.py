#!/usr/bin/env python3
"""Build a relative-path static GitHub Pages bundle from frontend/public/."""
from __future__ import annotations

import argparse
from pathlib import Path
import re
import shutil

ROOT = Path(__file__).resolve().parents[1]
PUBLIC = ROOT / "frontend" / "public"


def rewrite_html(html: str) -> str:
    html = re.sub(r'(href|src)="/assets/', r'\1="assets/', html)
    html = re.sub(
        r'href="/([a-z0-9._-]+\.html(?:[?#][^"]*)?)"',
        r'href="\1"',
        html,
    )
    html = html.replace('href="/"', 'href="./"')
    return html


def rewrite_js(js: str) -> str:
    for page in ("index.html", "login.html", "app.html", "admin.html", "support.html", "mfa-setup.html", "forgot-password.html"):
        js = js.replace(f"'/{page}", f"'{page}")
        js = js.replace(f"`/{page}", f"`{page}")
    js = js.replace("location.assign('/')", "location.assign('./')")
    return js


def build(output: Path) -> Path:
    output = output.resolve()
    if output.exists():
        shutil.rmtree(output)
    shutil.copytree(PUBLIC, output)

    for html_path in output.glob("*.html"):
        html_path.write_text(rewrite_html(html_path.read_text(encoding="utf-8")), encoding="utf-8")

    for js_path in (output / "assets").glob("*.js"):
        js_path.write_text(rewrite_js(js_path.read_text(encoding="utf-8")), encoding="utf-8")

    (output / ".nojekyll").write_text("", encoding="utf-8")
    return output


def main() -> None:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--output", type=Path, default=ROOT / "dist-pages")
    args = parser.parse_args()
    out = build(args.output)
    print(f"GitHub Pages static bundle created at {out}")


if __name__ == "__main__":
    main()
