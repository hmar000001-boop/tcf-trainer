#!/usr/bin/env bash
set -Eeuo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
python3 scripts/verify_project.py
./gradlew clean testDebugUnitTest lintDebug lintRelease assembleDebug assembleRelease
