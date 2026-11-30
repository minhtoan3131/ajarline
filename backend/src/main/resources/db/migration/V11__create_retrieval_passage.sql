-- vector is not a trusted extension. A local database gets it from the init script,
-- so this statement does nothing there. A test database creates it here.
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE retrieval_passage
(
    id                 uuid                     NOT NULL,
    content_id         uuid                     NOT NULL,
    source_revision    bigint                   NOT NULL,
    ordinal            integer                  NOT NULL,
    heading_path       text[]                   NOT NULL,
    passage_text       text                     NOT NULL,
    token_count        integer                  NOT NULL,
    embedding          vector(384)              NOT NULL,
    embedding_model    varchar(200)             NOT NULL,
    embedding_revision varchar(200)             NOT NULL,
    created_at         timestamp with time zone NOT NULL,

    CONSTRAINT pk_retrieval_passage PRIMARY KEY (id),
    CONSTRAINT fk_retrieval_passage_content_id FOREIGN KEY (content_id)
        REFERENCES retrieval_entity (content_id) ON DELETE CASCADE,
    CONSTRAINT uk_retrieval_passage_revision_ordinal
        UNIQUE (content_id, source_revision, ordinal),
    CONSTRAINT ck_retrieval_passage_source_revision_positive CHECK ( source_revision >= 1 ),
    CONSTRAINT ck_retrieval_passage_ordinal CHECK ( ordinal >= 0 ),
    CONSTRAINT ck_retrieval_passage_token_count_positive CHECK ( token_count > 0 )
);

-- The unique constraint also serves reads by content_id and source_revision.
-- A semantic search compares every eligible vector, so there is no vector index.

COMMENT ON TABLE retrieval_passage IS
    'Pieces of one content item, each with its own vector. A search may use them only when they have the revision of the search entity and its semantic state is READY.';
COMMENT ON COLUMN retrieval_passage.source_revision IS
    'Content revision that this passage was built from.';
COMMENT ON COLUMN retrieval_passage.ordinal IS
    'Position among the passages of the item, starting at 0.';
COMMENT ON COLUMN retrieval_passage.heading_path IS
    'Headings above the passage, from the top level down. Empty for the opening passage.';
COMMENT ON COLUMN retrieval_passage.passage_text IS
    'Text that was embedded, without any model prefix.';
COMMENT ON COLUMN retrieval_passage.token_count IS
    'Number of model tokens in passage_text.';
COMMENT ON COLUMN retrieval_passage.embedding IS
    'Vector of length 1 from the embedding model.';
COMMENT ON COLUMN retrieval_passage.embedding_model IS
    'Model that made the vector.';
COMMENT ON COLUMN retrieval_passage.embedding_revision IS
    'Revision of that model. Vectors of different revisions must not be compared.';
