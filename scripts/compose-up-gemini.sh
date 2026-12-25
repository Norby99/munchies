#!/usr/bin/env bash
#
# Starts the local stack with real Gemini suggestions.
#
# Asks for the Gemini API key without showing it, checks it, then runs composeUp. The key is never
# written to disk, printed, or passed as a command argument, and it is gone from the environment
# when this script ends. The running suggestion-service container keeps it until composeDown.
#
# Usage: scripts/compose-up-gemini.sh [extra Gradle arguments]

set -euo pipefail
set +x # Never trace: it would print the key.

cd "$(dirname "${BASH_SOURCE[0]}")/.."

# The model the service will use: its default, which compose does not override.
config=suggestion-service/src/main/resources/application.yml
model=$(sed -nE 's/.*\$\{GEMINI_MODEL:([^}]+)\}.*/\1/p' "$config")
if [[ -z "$model" ]]; then
  echo "No default GEMINI_MODEL found in $config." >&2
  exit 1
fi

if [[ ! -t 0 ]]; then
  echo "Run this script from an interactive terminal: it has to ask for the key." >&2
  exit 1
fi

read -rsp "Gemini API key (input is hidden): " GEMINI_API_KEY
echo
if [[ -z "$GEMINI_API_KEY" ]]; then
  echo "No key given." >&2
  exit 1
fi

# A real one-word prompt: looking the model up is not enough, it can succeed while calls are refused.
# The header goes through stdin, so the key does not show up in the process list.
answer=$(printf 'x-goog-api-key: %s\n' "$GEMINI_API_KEY" |
  curl -sS -m 40 -w '\n%{http_code}' -H @- -H 'Content-Type: application/json' \
    -d '{"contents":[{"parts":[{"text":"Say ok"}]}]}' \
    "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent") || {
  echo "Could not reach Gemini." >&2
  exit 1
}
status="${answer##*$'\n'}"

if [[ "$status" != 200 ]]; then
  reason=$(jq -r '.error.message // "no reason given"' <<<"${answer%$'\n'*}" 2>/dev/null) ||
    reason="unreadable answer"
  # Google's errors can quote the key.
  echo "Gemini refused the test prompt (HTTP $status): ${reason//"$GEMINI_API_KEY"/[key]}" >&2
  exit 1
fi
echo "Key accepted, model $model answers."

export GEMINI_API_KEY
export LLM_PROVIDER=gemini
# --no-daemon: a background Gradle daemon would keep the key in memory after the build.
./gradlew --no-daemon composeUp "$@"
