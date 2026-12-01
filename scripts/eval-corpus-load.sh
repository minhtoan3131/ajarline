#!/usr/bin/env bash
# Loads the corpus snapshot of evaluation/corpus into an evaluation database.
# The database must be migrated (start the backend on it once) and hold no content.
# A snapshot that does not match its checksum is refused; nothing is loaded.
#
# Usage:
#   scripts/eval-corpus-load.sh [database]      (default: ajarline_eval)

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
DATABASE="${1:-ajarline_eval}"
CORPUS_DIR="$REPO_ROOT/evaluation/corpus"

fail() {
  echo "eval-corpus-load: $*" >&2
  exit 1
}

[ -f "$CORPUS_DIR/corpus.sql" ] && [ -f "$CORPUS_DIR/corpus.sql.sha256" ] \
  || fail "corpus.sql or corpus.sql.sha256 is missing in $CORPUS_DIR."
(cd "$CORPUS_DIR" && shasum -a 256 -c corpus.sql.sha256 >/dev/null 2>&1) \
  || fail "corpus.sql does not match corpus.sql.sha256. Nothing was loaded."

CONTAINER="$(docker ps -q \
  --filter label=com.docker.compose.project=ajarline-local \
  --filter label=com.docker.compose.service=postgres)"
[ -n "$CONTAINER" ] || fail "the database container is not running. Start it with scripts/deps-up.sh."

run_psql() {
  docker exec -i "$CONTAINER" psql -U postgres -d "$DATABASE" -X -q -v ON_ERROR_STOP=1 "$@"
}

migrated="$(run_psql -At -c "SELECT to_regclass('public.content_item') IS NOT NULL")" \
  || fail "cannot read the database $DATABASE."
[ "$migrated" = "t" ] || fail "the database $DATABASE is not migrated. Start the backend on it once, then stop it."

existing="$(run_psql -At -c "SELECT (SELECT count(*) FROM content_item) + (SELECT count(*) FROM topic)")"
[ "$existing" -eq 0 ] || fail "the database $DATABASE already holds content or Topics. Use an empty database."

run_psql --single-transaction -f - < "$CORPUS_DIR/corpus.sql"

echo "Loaded the snapshot into $DATABASE:"
run_psql -At -c "SELECT type || ': ' || count(*) FROM content_item GROUP BY type ORDER BY type"
