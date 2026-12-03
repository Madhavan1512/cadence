#!/usr/bin/env python3
"""Build a clean Cadence source ZIP without local secrets or runtime data."""
from __future__ import annotations

import argparse
from pathlib import Path
import zipfile

ROOT = Path(__file__).resolve().parents[1]
ALLOWED_ENV_TEMPLATES = {".env.example", ".env.local.example"}
EXCLUDED_DIRS = {
    ".git", ".idea", ".vscode", "__pycache__", "node_modules",
    "target", "dist", "dist-pages", "backups", ".pytest_cache", ".mypy_cache",
}
EXCLUDED_SUFFIXES = {
    ".pyc", ".log", ".sqlite", ".sqlite3", ".db", ".dump", ".bak",
    ".pem", ".p12", ".pfx", ".jks", ".keystore",
}
EXCLUDED_NAMES = {"id_rsa", "id_ed25519", "known_hosts"}


def should_include(path: Path) -> bool:
    rel = path.relative_to(ROOT)
    if any(part in EXCLUDED_DIRS for part in rel.parts):
        return False
    name = path.name
    if name in EXCLUDED_NAMES or path.suffix.lower() in EXCLUDED_SUFFIXES:
        return False
    if name == ".env" or (name.startswith(".env.") and name not in ALLOWED_ENV_TEMPLATES):
        return False
    return path.is_file()


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--output", type=Path, help="Output ZIP path (default: dist/Cadence_SaaS_Foundation_vVERSION.zip)")
    args = parser.parse_args()

    version = (ROOT / "VERSION").read_text(encoding="utf-8").strip()
    output = args.output or ROOT / "dist" / f"Cadence_SaaS_Foundation_v{version}.zip"
    output = output.resolve()
    output.parent.mkdir(parents=True, exist_ok=True)
    archive_root = f"Cadence_SaaS_Foundation_v{version}"

    files = sorted(path for path in ROOT.rglob("*") if should_include(path))
    with zipfile.ZipFile(output, "w", compression=zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for path in files:
            rel = path.relative_to(ROOT).as_posix()
            archive.write(path, f"{archive_root}/{rel}")

    from check_release_hygiene import validate_archive
    validate_archive(output)
    print(f"Created {output} ({len(files)} files, version {version})")


if __name__ == "__main__":
    main()
