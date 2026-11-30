#!/usr/bin/env bash
# Starts the dependencies (see deps-up.sh), then the backend and the frontend in the background.
# Returns when both are ready. A part that is already running is left as it is.
#
# Usage:
#   scripts/dev-up.sh
#
# Logs: .tmp/dev/backend.log and .tmp/dev/frontend.log
# Stop: scripts/dev-down.sh

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
SECRETS_DIR="${AJARLINE_SECRETS_DIR:-$HOME/.config/ajarline/secrets}"
LOG_DIR="$REPO_ROOT/.tmp/dev"
BACKEND_WAIT_SECONDS=300
FRONTEND_WAIT_SECONDS=60

# shellcheck source=lib-dev.sh
source "$REPO_ROOT/scripts/lib-dev.sh"

cd "$REPO_ROOT"

fail() {
  echo "dev-up: $*" >&2
  exit 1
}

command -v lsof >/dev/null || fail "the lsof command is not installed."
command -v npm >/dev/null || fail "the npm command is not installed."

# The backend needs Java 25, which may not be the default Java of this machine.
if [ -x /usr/libexec/java_home ]; then
  JAVA_HOME="$(/usr/libexec/java_home -v 25)" || fail "Java 25 is not installed."
  export JAVA_HOME
fi

"$REPO_ROOT/scripts/deps-up.sh"

mkdir -p "$LOG_DIR"

# Usage: require_free_port <port>
require_free_port() {
  local pid
  for pid in $(listeners "$1"); do
    fail "port $1 is used by PID $pid, which is outside this repository."
  done
}

# Usage: wait_ready <name> <port> <started pid> <timeout seconds> <log file>
wait_ready() {
  local name="$1" port="$2" pid="$3" deadline=$((SECONDS + $4)) log="$5"
  echo "Waiting for the $name on port $port. Log: $log"
  until [ -n "$(listeners "$port")" ]; do
    if ! kill -0 "$pid" 2>/dev/null; then
      tail -40 "$log" >&2
      fail "the $name stopped while starting. Full log: $log"
    fi
    if [ "$SECONDS" -ge "$deadline" ]; then
      fail "the $name is not ready in time and is still running. See $log, or stop it with scripts/dev-down.sh"
    fi
    sleep 2
  done
  echo "The $name is ready."
}

if [ -n "$(backend_pids)" ]; then
  echo "The backend is already running."
else
  require_free_port "$BACKEND_PORT"
  echo "Starting the backend..."
  (
    cd backend
    SPRING_DATASOURCE_URL=jdbc:postgresql://127.0.0.1:5433/ajarline \
    SPRING_DATASOURCE_USERNAME=ajarline \
    SPRING_CONFIG_IMPORT="configtree:$SECRETS_DIR/" \
    SPRING_PROFILES_ACTIVE=local \
    exec nohup ./mvnw spring-boot:run </dev/null >"$LOG_DIR/backend.log" 2>&1
  ) &
  wait_ready backend "$BACKEND_PORT" $! "$BACKEND_WAIT_SECONDS" "$LOG_DIR/backend.log"
fi

if [ -n "$(frontend_pids)" ]; then
  echo "The frontend is already running."
else
  require_free_port "$FRONTEND_PORT"
  echo "Starting the frontend..."
  (
    cd frontend
    # --strictPort: fail instead of silently moving to another port.
    exec nohup npm run dev -- --strictPort </dev/null >"$LOG_DIR/frontend.log" 2>&1
  ) &
  wait_ready frontend "$FRONTEND_PORT" $! "$FRONTEND_WAIT_SECONDS" "$LOG_DIR/frontend.log"
fi

cat <<EOF

The application is running: http://localhost:$FRONTEND_PORT
Logs: $LOG_DIR
EOF
