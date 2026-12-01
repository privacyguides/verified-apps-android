#!/usr/bin/env bash
# SPDX-FileCopyrightText: 2026 Jonah Aragon
# SPDX-License-Identifier: MIT

# Read named fields from a 1Password item and export them as masked env vars
# via GITHUB_ENV for later steps. Fails on missing, empty, or CHANGEME values.
# Needs `op` on PATH and OP_SERVICE_ACCOUNT_TOKEN set. See secrets/README.md.
#
# Usage: op-env.sh <item> FIELD [FIELD ...]
set -euo pipefail
set +x  # never echo plaintext, even if xtrace is inherited

if [ "$#" -lt 2 ]; then
  echo "usage: $0 <item> FIELD [FIELD ...]" >&2
  exit 2
fi

ITEM="op://${OP_VAULT:-verified-apps-ci}/$1"
shift

if [ -z "${GITHUB_ENV:-}" ]; then
  echo "GITHUB_ENV is not set; this script is meant for GitHub Actions or a compatible runner." >&2
  exit 1
fi

for key in "$@"; do
  if ! value="$(op read "${ITEM}/${key}")"; then
    echo "::error::Failed to read ${ITEM}/${key}. Is OP_SERVICE_ACCOUNT_TOKEN set and can it read the vault?" >&2
    exit 1
  fi
  if [ -z "$value" ] || [ "$value" = "CHANGEME" ] || [ "$value" = "null" ]; then
    echo "::error::${ITEM}/${key} is empty or still a placeholder. Populate it in 1Password." >&2
    exit 1
  fi

  # Mask each line before it can reach a log. % and CR are escaped because the
  # runner percent-decodes mask payloads.
  while IFS= read -r line; do
    [ -n "$line" ] || continue
    masked=${line//'%'/%25}
    masked=${masked//$'\r'/%0D}
    printf '%s\n' "::add-mask::${masked}"
  done <<<"$value"

  # Random delimiter so a value can't terminate its own heredoc.
  delim="OP_EOF_$(od -An -N16 -tx1 /dev/urandom | tr -d ' \n')"
  while [ "${value#*"$delim"}" != "$value" ]; do
    delim="OP_EOF_$(od -An -N16 -tx1 /dev/urandom | tr -d ' \n')"
  done
  {
    printf '%s\n' "${key}<<${delim}"
    printf '%s\n' "$value"
    printf '%s\n' "${delim}"
  } >> "$GITHUB_ENV"
done

echo "Exported from ${ITEM}: $*"
