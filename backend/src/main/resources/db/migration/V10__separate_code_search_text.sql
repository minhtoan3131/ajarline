ALTER TABLE retrieval_entity
    ADD COLUMN lexical_text_code text     NOT NULL DEFAULT '',
    ADD COLUMN code_vector       tsvector NOT NULL DEFAULT ''::tsvector;

-- The defaults only fill the rows that already exist. A new row must give both values.
ALTER TABLE retrieval_entity
    ALTER COLUMN lexical_text_code DROP DEFAULT,
    ALTER COLUMN code_vector DROP DEFAULT;

CREATE INDEX ix_retrieval_entity_code_vector ON retrieval_entity USING gin (code_vector);

COMMENT ON COLUMN retrieval_entity.lexical_text_code IS
    'Search text from the identifiers in code blocks. It is not part of search_vector.';
COMMENT ON COLUMN retrieval_entity.code_vector IS
    'Full text search value of lexical_text_code. A search can tell a match in code from a match in other text.';

-- The rules that build the search data changed, so every item is built again.
INSERT INTO retrieval_projection_job
    (id, content_id, target_revision, state, attempt_count, available_at, created_at)
SELECT gen_random_uuid(), id, revision, 'PENDING', 0, now(), now()
  FROM content_item;
