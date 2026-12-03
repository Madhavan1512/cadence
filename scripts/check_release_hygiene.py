#!/usr/bin/env python3
"""Fail if a release archive contains local secrets, runtime data or build output."""
from __future__ import annotations

import argparse
from pathlib import PurePosixPath
import zipfile

ALLOWED_ENV_TEMPLATES = {".env.example", ".env.local.example"}
FORBIDDEN_DIRS = {".git", ".idea", ".vscode", "__pycache__", "node_modules", "target", "dist"}
FORBIDDEN_SUFFIXES = {
    ".pyc", ".log", ".sqlite", ".sqlite3", ".db", ".dump", ".bak",
    ".pem", ".p12", ".pfx", ".jks", ".keystore",
}
FORBIDDEN_NAMES = {"id_rsa", "id_ed25519", "known_hosts"}


def validate_archive(path) -> None:
    with zipfile.ZipFile(path) as archive:
        names = [PurePosixPath(name) for name in archive.namelist() if not name.endswith("/")]
        problems = []
        for name in names:
            if any(part in FORBIDDEN_DIRS for part in name.parts):
                problems.append(f"runtime/build directory: {name}")
            if name.name in FORBIDDEN_NAMES or name.suffix.lower() in FORBIDDEN_SUFFIXES:
                problems.append(f"private key, runtime or log file: {name}")
            if name.name == ".env" or (name.name.startswith(".env.") and name.name not in ALLOWED_ENV_TEMPLATES):
                problems.append(f"environment secret file: {name}")
        if problems:
            raise SystemExit("Release archive hygiene failed:\n- " + "\n- ".join(problems))
        required = {"VERSION", ".env.example", ".env.local.example"}
        archive_names = {p.name for p in names}
        missing = required - archive_names
        if missing:
            raise SystemExit("Release archive is missing required templates/metadata: " + ", ".join(sorted(missing)))
        if not names:
            raise SystemExit("Release archive is empty.")
        print(f"Release archive hygiene passed: {len(names)} files; no local env secrets/runtime data.")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--archive", required=True)
    args = parser.parse_args()
    validate_archive(args.archive)


if __name__ == "__main__":
    main()
