#!/usr/bin/env bash
# Stops the application (see dev-down.sh), then the containers it depends on.
# The containers and the database data are kept.
# Docker itself keeps running because other projects may use it.
#
# Usage:
#   scripts/deps-down.sh

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"

cd "$REPO_ROOT"

fail() {
  echo "deps-down: $*" >&2
  exit 1
}

command -v docker >/dev/null || fail "the docker command is not installed."

# The application cannot work without the database, so it is stopped first.
"$REPO_ROOT/scripts/dev-down.sh"

if ! docker info >/dev/null 2>&1; then
  echo "Docker is not running, so there is nothing to stop."
  exit 0
fi

# Compose reads this variable even to stop a container. The value is not used here.
AJARLINE_DB_PASSWORD="${AJARLINE_DB_PASSWORD:-unused}" docker compose stop \
  || fail "cannot stop the containers. See: docker compose ps"

echo "The containers are stopped. The database data is kept."
