#!/usr/bin/env bash
# Stops the local backend and frontend. Only processes that run inside this repository are stopped.
# The database keeps running; stop it with scripts/deps-down.sh.
#
# Usage:
#   scripts/dev-down.sh           ask the processes to stop
#   scripts/dev-down.sh --force   also kill the processes that do not stop in time

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
WAIT_SECONDS=30

# shellcheck source=lib-dev.sh
source "$REPO_ROOT/scripts/lib-dev.sh"

fail() {
  echo "dev-down: $*" >&2
  exit 1
}

FORCE=""
case "${1:-}" in
  "") ;;
  --force) FORCE=1 ;;
  *) fail "unknown option: $1. Usage: scripts/dev-down.sh [--force]" ;;
esac

command -v lsof >/dev/null || fail "the lsof command is not installed."

PIDS=""
for pid in $({ backend_pids; frontend_pids; } | sort -un); do
  PIDS="$PIDS $pid"
done

if [ -z "$PIDS" ]; then
  echo "The application is not running."
else
  for pid in $PIDS; do
    echo "Stopping PID $pid: $(ps -o command= -p "$pid" 2>/dev/null | cut -c1-100)"
    kill "$pid" 2>/dev/null || true
  done

  # Spring Boot needs some time to finish the running requests.
  deadline=$((SECONDS + WAIT_SECONDS))
  while :; do
    alive=""
    for pid in $PIDS; do
      if kill -0 "$pid" 2>/dev/null; then
        alive="$alive $pid"
      fi
    done
    [ -n "$alive" ] && [ "$SECONDS" -lt "$deadline" ] || break
    sleep 1
  done

  if [ -n "$alive" ]; then
    [ -n "$FORCE" ] || fail "still running:$alive. Run: scripts/dev-down.sh --force"
    echo "Killing:$alive"
    # A process may exit between the check and the kill.
    kill -9 $alive 2>/dev/null || true
  fi

  echo "The application is stopped."
fi

# A port used by a program outside this repository is reported, never stopped.
for port in "$BACKEND_PORT" "$FRONTEND_PORT"; do
  for pid in $(listeners "$port"); do
    if ! in_repo "$pid"; then
      echo "Port $port is used by PID $pid, which is outside this repository. It is left running."
    fi
  done
done
