#!/usr/bin/env bash
# Reproducible Gradle bootstrap launcher. It is intentionally self-contained so the
# repository does not need to commit the binary Gradle Wrapper JAR.
set -Eeuo pipefail

GRADLE_VERSION="9.9.3"
GRADLE_SHA256="4f2135b741f272acc88c168a52202a0a63fceee0cd61ee753da79694cd2b1e4b"
DISTRIBUTION_URL="https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip"

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
USER_GRADLE_HOME="${GRADLE_USER_HOME:-${HOME}/.gradle}"
CACHE_ROOT="${USER_GRADLE_HOME}/tcf-trainer/bootstrap"
INSTALL_DIR="${CACHE_ROOT}/gradle-${GRADLE_VERSION}"
GRADLE_BIN="${INSTALL_DIR}/bin/gradle"
ARCHIVE="${CACHE_ROOT}/gradle-${GRADLE_VERSION}-bin.zip"
LOCK_DIR="${CACHE_ROOT}/.gradle-${GRADLE_VERSION}.lock"

checksum_file() {
  local file="$1"
  if command -v sha256sum >/dev/null 2>&1; then
    sha256sum "$file" | awk '{print $1}'
  elif command -v shasum >/dev/null 2>&1; then
    shasum -a 256 "$file" | awk '{print $1}'
  else
    echo "Neither sha256sum nor shasum is available; cannot verify Gradle download." >&2
    return 2
  fi
}

valid_install() {
  [[ -x "$GRADLE_BIN" ]] || return 1
  "$GRADLE_BIN" --version 2>/dev/null | grep -Fq "Gradle ${GRADLE_VERSION}"
}

acquire_lock() {
  local attempt
  for attempt in $(seq 1 120); do
    if mkdir "$LOCK_DIR" 2>/dev/null; then
      printf '%s\n' "$$" > "${LOCK_DIR}/pid"
      LOCK_HELD=1
      return 0
    fi
    if valid_install; then return 1; fi
    if [[ -f "${LOCK_DIR}/pid" ]]; then
      local lock_pid
      lock_pid="$(cat "${LOCK_DIR}/pid" 2>/dev/null || true)"
      if [[ "$lock_pid" =~ ^[0-9]+$ ]] && ! kill -0 "$lock_pid" 2>/dev/null; then
        rm -rf "$LOCK_DIR"
        continue
      fi
    fi
    sleep 1
  done
  echo "Timed out waiting for another Gradle bootstrap process." >&2
  return 2
}

LOCK_HELD=0
cleanup() {
  if [[ "$LOCK_HELD" == "1" ]]; then rm -rf "$LOCK_DIR"; fi
}
trap cleanup EXIT INT TERM

if ! valid_install; then
  mkdir -p "$CACHE_ROOT"
  acquire_lock || {
    lock_status=$?
    if [[ "$lock_status" == "1" ]] && valid_install; then :; else exit "$lock_status"; fi
  }
  if ! valid_install; then
    tmp_archive="${ARCHIVE}.part.$$"
    staging="${INSTALL_DIR}.extracting.$$"
    rm -f "$tmp_archive"
    rm -rf "$staging"
    echo "Downloading Gradle ${GRADLE_VERSION} (official SHA-256 verification enabled)…" >&2
    if command -v curl >/dev/null 2>&1; then
      curl --fail --location --retry 3 --retry-delay 2 --connect-timeout 20 "$DISTRIBUTION_URL" --output "$tmp_archive"
    elif command -v wget >/dev/null 2>&1; then
      wget --tries=3 --timeout=20 --output-document="$tmp_archive" "$DISTRIBUTION_URL"
    else
      echo "Install curl or wget to download the pinned Gradle distribution." >&2
      exit 2
    fi
    actual_sha="$(checksum_file "$tmp_archive")"
    if [[ "$actual_sha" != "$GRADLE_SHA256" ]]; then
      rm -f "$tmp_archive"
      echo "Gradle checksum mismatch. Expected ${GRADLE_SHA256}; received ${actual_sha}." >&2
      exit 3
    fi
    mv "$tmp_archive" "$ARCHIVE"
    command -v unzip >/dev/null 2>&1 || { echo "unzip is required to extract Gradle." >&2; exit 2; }
    mkdir -p "$staging"
    unzip -q "$ARCHIVE" -d "$staging"
    [[ -x "${staging}/gradle-${GRADLE_VERSION}/bin/gradle" ]] || {
      echo "Gradle archive did not contain the expected executable." >&2
      exit 3
    }
    rm -rf "$INSTALL_DIR"
    mv "${staging}/gradle-${GRADLE_VERSION}" "$INSTALL_DIR"
    rm -rf "$staging"
  fi
fi

if ! valid_install; then
  echo "Pinned Gradle ${GRADLE_VERSION} could not be installed or verified." >&2
  exit 3
fi

cd "$ROOT_DIR"
"$GRADLE_BIN" --no-daemon "$@"
