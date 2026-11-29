#!/usr/bin/env bash
# SPDX-FileCopyrightText: 2026 Jonah Aragon
# SPDX-License-Identifier: MIT

# Codeberg (Forgejo) API helpers for sync-releases.yml. Source this file; it
# needs CB_SYNC_TOKEN in the environment.

API_BODY="$(mktemp)"
trap 'rm -f "$API_BODY"' EXIT

# Forgejo API call: body to $API_BODY, HTTP status to stdout.
api() {
  curl -sS -o "$API_BODY" -w '%{http_code}' \
    -H "Authorization: token ${CB_SYNC_TOKEN}" \
    -H "Accept: application/json" \
    "$@"
}

# Log only the .message field, never the raw body (it could echo auth).
api_err() {
  if ! jq -r '"Codeberg said: " + (.message // "(no message field in error body)")' "$API_BODY" >&2 2>/dev/null; then
    echo "Codeberg error body was not JSON; withheld from logs." >&2
  fi
}

urlencode() { jq -rn --arg x "$1" '$x | @uri'; }
