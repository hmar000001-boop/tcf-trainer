#!/usr/bin/env python3
"""Regenerate the SHA-256 source manifest used by the V3 handoff."""

from __future__ import annotations

import hashlib
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
MANIFEST = ROOT / "docs/PROJECT_MANIFEST.txt"
EXCLUDED_DIRS = {".git", ".gradle", ".idea", "build"}
EXCLUDED_SUFFIXES = {".apk", ".aab", ".jks", ".keystore"}
EXCLUDED_NAMES = {"local.properties", MANIFEST.name}


def included(path: Path) -> bool:
    if not path.is_file() or path.name in EXCLUDED_NAMES or path.suffix in EXCLUDED_SUFFIXES:
        return False
    if any(part in EXCLUDED_DIRS for part in path.relative_to(ROOT).parts):
        return False
    return True


def main() -> None:
    files = sorted((path for path in ROOT.rglob("*") if included(path)), key=lambda path: path.as_posix())
    lines = [
        "TCF Trainer — V3.1 source manifest",
        "Generated: 2026-12-03",
        f"Files (excluding this manifest): {len(files)}",
        "SHA-256  Path",
    ]
    for path in files:
        digest = hashlib.sha256(path.read_bytes()).hexdigest()
        lines.append(f"{digest}  {path.relative_to(ROOT).as_posix()}")
    MANIFEST.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"Updated {MANIFEST.relative_to(ROOT)} with {len(files)} SHA-256 entries")


if __name__ == "__main__":
    main()
