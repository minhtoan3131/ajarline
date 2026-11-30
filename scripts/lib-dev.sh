# shellcheck shell=bash
# Shared helpers for dev-up.sh and dev-down.sh (sourced, not executed directly).
# The caller sets REPO_ROOT to the physical path of the repository.

BACKEND_PORT=8080
FRONTEND_PORT=5173

listeners() {
  lsof -t -nP -iTCP:"$1" -sTCP:LISTEN 2>/dev/null || true
}

in_repo() {
  local dir
  dir="$(lsof -a -p "$1" -d cwd -Fn 2>/dev/null | sed -n 's/^n//p')"
  case "$dir/" in
    "$REPO_ROOT"/*) return 0 ;;
    *) return 1 ;;
  esac
}

# Backend processes of this repository, including one that is still starting.
backend_pids() {
  local pid
  for pid in $({ listeners "$BACKEND_PORT"; pgrep -f 'spring-boot:run' || true; } | sort -un); do
    if in_repo "$pid"; then echo "$pid"; fi
  done
}

# Frontend processes of this repository, including one that uses another port.
frontend_pids() {
  local pid
  for pid in $({ listeners "$FRONTEND_PORT"; pgrep -f 'node_modules/\.bin/vite( |$)' || true; } | sort -un); do
    if in_repo "$pid"; then echo "$pid"; fi
  done
}
