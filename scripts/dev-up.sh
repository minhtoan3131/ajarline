#!/usr/bin/env bash
# Starts the local database and prints the commands to run the backend and the frontend.
#
# Usage:
#   scripts/dev-up.sh

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SECRETS_DIR="${AJARLINE_SECRETS_DIR:-$HOME/.config/ajarline/secrets}"
LEGACY_CONTAINER="ajarline-local-postgres"
WAIT_SECONDS=90

cd "$REPO_ROOT"

fail() {
  echo "dev-up: $*" >&2
  exit 1
}

[ -f .env ] || fail ".env not found. Copy .env.example to .env and set POSTGRES_PASSWORD."
[ -f "$SECRETS_DIR/spring.datasource.password" ] \
  || fail "missing $SECRETS_DIR/spring.datasource.password"

# The application role must use the password the backend reads from the secrets folder.
AJARLINE_DB_PASSWORD="$(<"$SECRETS_DIR/spring.datasource.password")"
export AJARLINE_DB_PASSWORD

# The old hand-made container uses the same port. Stopping it keeps its data.
if [ "$(docker inspect --format '{{.State.Running}}' "$LEGACY_CONTAINER" 2>/dev/null || true)" = "true" ]; then
  echo "Stopping $LEGACY_CONTAINER because it uses port 5433."
  docker stop "$LEGACY_CONTAINER" >/dev/null
fi

docker compose up -d --wait --wait-timeout "$WAIT_SECONDS" postgres \
  || fail "the database is not healthy. See: docker compose logs postgres"

cat <<EOF

The database is healthy on 127.0.0.1:5433.

Backend (terminal 1):
  cd $REPO_ROOT/backend
  SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:5433/ajarline \\
  SPRING_DATASOURCE_USERNAME=ajarline \\
  SPRING_CONFIG_IMPORT=configtree:$SECRETS_DIR/ \\
  SPRING_PROFILES_ACTIVE=local \\
  ./mvnw spring-boot:run

Frontend (terminal 2):
  cd $REPO_ROOT/frontend
  npm run dev
EOF
