#!/usr/bin/env bash
# Looks for keys and passwords that must never be published.
#
#   scripts/check-secrets.sh              checks every file Git tracks
#   scripts/check-secrets.sh app.apk ...  checks finished builds: APKs, app bundles, folders
#
# The Supabase address and publishable key are public by design, so builds may contain them.
set -euo pipefail

# Google API keys (both formats), Supabase secret keys, private keys, GitHub tokens.
readonly SECRETS='AIza[0-9A-Za-z_-]{35}|AQ\.[0-9A-Za-z_-]{30,}|sb_secret_[0-9A-Za-z_-]{10,}|-----BEGIN [A-Z ]*PRIVATE KEY-----|gh[pousr]_[0-9A-Za-z]{36}'
# The start of a JSON web token whose payload names Supabase's all-powerful role, in base64's three alignments.
readonly SERVICE_ROLE='eyJ[0-9A-Za-z_-]+\.[0-9A-Za-z_-]*(c2VydmljZV9yb2xl|NlcnZpY2Vfcm9sZ|zZXJ2aWNlX3JvbG)'

fail() {
    # Names the file only: printing the match would publish it in the build log.
    echo "Secret found in: $1" >&2
    exit 1
}

search() {
    local found
    found=$(grep -rlaE -e "$SECRETS" -e "$SERVICE_ROLE" "$1" || true)
    if [[ -n "$found" ]]; then fail "$found"; fi
}

if [[ $# -eq 0 ]]; then
    found=$(git grep -lIE -e "$SECRETS" -e "$SERVICE_ROLE" || true)
    if [[ -n "$found" ]]; then fail "$found"; fi
    files=$(git ls-files | grep -E '(^|/)(local\.properties|Local\.xcconfig)$|\.(jks|keystore|p12|p8|mobileprovision)$' || true)
    if [[ -n "$files" ]]; then fail "$files"; fi
    echo "No secrets in the tracked files."
    exit 0
fi

for build in "$@"; do
    if [[ ! -e "$build" ]]; then
        echo "Nothing to check at $build" >&2
        exit 1
    fi
    if [[ -d "$build" ]]; then
        search "$build"
    else
        unpacked=$(mktemp -d)
        unzip -q "$build" -d "$unpacked"
        search "$unpacked"
        rm -rf "$unpacked"
    fi
    echo "No secrets in $build."
done
