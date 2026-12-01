#!/usr/bin/env bash
# Saves the corpus of an evaluation database as a snapshot in evaluation/corpus:
#   corpus.sql         the content, the Topics and the vocabulary, in a fixed order
#   corpus.sql.sha256  the checksum of corpus.sql; it names the corpus
#   index.tsv          id, type, slug and title of every item, to write judgments
# The same data gives the same bytes, so the same checksum.
# The projection tables are not saved: the projection builds them again.
#
# Usage:
#   scripts/eval-corpus-snapshot.sh [database]      (default: ajarline_eval)

set -euo pipefail

REPO_ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)"
DATABASE="${1:-ajarline_eval}"
OUT_DIR="$REPO_ROOT/evaluation/corpus"

# Each table with the key that fixes the order of its rows.
# The tables come in the order the foreign keys need.
TABLES=(
  "topic|id"
  "content_item|id"
  "article|content_id"
  "series|content_id"
  "module|content_id"
  "module_article|article_id"
  "news|content_id"
  "content_topic|content_id, topic_id"
  "retrieval_concept|id"
  "retrieval_concept_expression|id"
  "retrieval_vocabulary_state|id"
)

fail() {
  echo "eval-corpus-snapshot: $*" >&2
  exit 1
}

CONTAINER="$(docker ps -q \
  --filter label=com.docker.compose.project=ajarline-local \
  --filter label=com.docker.compose.service=postgres)"
[ -n "$CONTAINER" ] || fail "the database container is not running. Start it with scripts/deps-up.sh."

# The time zone and the date style are fixed, so the text of a date does not depend on this machine.
run_psql() {
  docker exec -e PGTZ=UTC -e 'PGDATESTYLE=ISO, YMD' "$CONTAINER" \
    psql -U postgres -d "$DATABASE" -X -q -v ON_ERROR_STOP=1 "$@"
}

total="$(run_psql -At -c 'SELECT count(*) FROM content_item')" \
  || fail "cannot read the database $DATABASE."
[ "$total" -gt 0 ] || fail "the database $DATABASE has no content. Import the corpus first."

not_public="$(run_psql -At -c "SELECT count(*) FROM content_item WHERE status <> 'PUBLISHED'")"
[ "$not_public" -eq 0 ] || fail "$not_public items are not public. The corpus is the public content only."

WORK_DIR="$(mktemp -d)"
trap 'rm -rf "$WORK_DIR"' EXIT

{
  printf '%s\n' "-- Corpus snapshot of an evaluation database."
  printf '%s\n' "-- Written by scripts/eval-corpus-snapshot.sh. Do not edit: the checksum would not match."
  printf '%s\n' "SET client_encoding = 'UTF8';"
  for entry in "${TABLES[@]}"; do
    table="${entry%%|*}"
    order="${entry#*|}"
    columns="$(run_psql -At -c "SELECT string_agg(quote_ident(column_name), ', ' ORDER BY ordinal_position) FROM information_schema.columns WHERE table_schema = 'public' AND table_name = '$table'")"
    [ -n "$columns" ] || fail "the table $table was not found."
    printf '\n'
    if [ "$table" = "retrieval_vocabulary_state" ]; then
      # The migration already inserted the first row of this table.
      printf '%s\n' "DELETE FROM retrieval_vocabulary_state;"
    fi
    printf '%s\n' "COPY $table ($columns) FROM stdin;"
    run_psql -c "COPY (SELECT $columns FROM $table ORDER BY $order) TO STDOUT"
    printf '%s\n' '\.'
  done
} > "$WORK_DIR/corpus.sql"

{
  printf 'id\ttype\tslug\ttitle\n'
  run_psql -c "COPY (SELECT id, type, slug, title FROM content_item ORDER BY type, slug) TO STDOUT"
} > "$WORK_DIR/index.tsv"

mkdir -p "$OUT_DIR"
mv "$WORK_DIR/corpus.sql" "$OUT_DIR/corpus.sql"
mv "$WORK_DIR/index.tsv" "$OUT_DIR/index.tsv"
(cd "$OUT_DIR" && shasum -a 256 corpus.sql > corpus.sql.sha256)

echo "Snapshot of $DATABASE written to $OUT_DIR:"
(cd "$OUT_DIR" && cat corpus.sql.sha256)
run_psql -At -c "SELECT type || ': ' || count(*) FROM content_item GROUP BY type ORDER BY type"
