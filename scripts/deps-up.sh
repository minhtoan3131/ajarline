#!/usr/bin/env bash
# Starts everything the application depends on: Docker and the database container.
# Also installs missing frontend packages and checks the embedding model.
# It does not start the application.
#
# Usage:
#   scripts/deps-up.sh

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
SECRETS_DIR="${AJARLINE_SECRETS_DIR:-$HOME/.config/ajarline/secrets}"
LEGACY_CONTAINER="ajarline-local-postgres"
MODEL_DIR="model/downloads/multilingual-e5-small"
DOCKER_WAIT_SECONDS=90
WAIT_SECONDS=90

cd "$REPO_ROOT"

fail() {
  echo "deps-up: $*" >&2
  exit 1
}

warn() {
  echo "deps-up: warning: $*" >&2
}

[ -f .env ] || fail ".env not found. Copy .env.example to .env and set POSTGRES_PASSWORD."
[ -f "$SECRETS_DIR/spring.datasource.password" ] \
  || fail "missing $SECRETS_DIR/spring.datasource.password"

command -v docker >/dev/null || fail "the docker command is not installed."

if ! docker info >/dev/null 2>&1; then
  [ "$(uname)" = "Darwin" ] || fail "Docker is not running. Start it and try again."
  echo "Starting Docker Desktop..."
  open -a Docker || fail "cannot open Docker Desktop. Start Docker and try again."
  deadline=$((SECONDS + DOCKER_WAIT_SECONDS))
  until docker info >/dev/null 2>&1; do
    [ "$SECONDS" -lt "$deadline" ] \
      || fail "Docker is still not ready after ${DOCKER_WAIT_SECONDS}s."
    sleep 2
  done
fi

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

if [ ! -d frontend/node_modules ]; then
  command -v npm >/dev/null || fail "the npm command is not installed."
  echo "Installing the frontend packages..."
  npm --prefix frontend ci || fail "cannot install the frontend packages."
fi

# This check only warns: the application runs without the model.
for file in model.onnx tokenizer.json; do
  [ -f "$MODEL_DIR/$file" ] \
    || warn "missing $MODEL_DIR/$file. The backend runs, but without the embedding model."
done

echo
echo "The database is healthy on 127.0.0.1:5433."
