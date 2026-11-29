CREATE TABLE retrieval_entity
(
    content_id         uuid                     NOT NULL,
    result_type        varchar(16)              NOT NULL,
    source_revision    bigint                   NOT NULL,
    projection_version integer                  NOT NULL,
    title_snapshot     varchar(300)             NOT NULL,
    summary_snapshot   text                     NOT NULL,
    lexical_text_a     text                     NOT NULL,
    lexical_text_b     text                     NOT NULL,
    lexical_text_c     text                     NOT NULL,
    lexical_text_d     text                     NOT NULL,
    search_vector      tsvector                 NOT NULL,
    freshness_at       timestamp with time zone,
    semantic_state     varchar(16)              NOT NULL,
    semantic_ready_at  timestamp with time zone,
    activated_at       timestamp with time zone NOT NULL,
    updated_at         timestamp with time zone NOT NULL,

    CONSTRAINT pk_retrieval_entity PRIMARY KEY (content_id),
    CONSTRAINT fk_retrieval_entity_content_id FOREIGN KEY (content_id)
        REFERENCES content_item (id) ON DELETE CASCADE,
    CONSTRAINT ck_retrieval_entity_result_type
        CHECK ( result_type IN ('ARTICLE', 'SERIES', 'MODULE', 'NEWS') ),
    CONSTRAINT ck_retrieval_entity_source_revision_positive CHECK ( source_revision >= 1 ),
    CONSTRAINT ck_retrieval_entity_projection_version_positive CHECK ( projection_version >= 1 ),
    CONSTRAINT ck_retrieval_entity_semantic_state
        CHECK ( semantic_state IN ('PENDING', 'READY', 'FAILED') )
);

CREATE INDEX ix_retrieval_entity_search_vector ON retrieval_entity USING gin (search_vector);
CREATE INDEX ix_retrieval_entity_result_type ON retrieval_entity (result_type);

COMMENT ON TABLE retrieval_entity IS
    'Search data of one content item, built from its own text only. It can be rebuilt. It does not say whether the item is public.';
COMMENT ON COLUMN retrieval_entity.source_revision IS
    'Content revision that this data was built from.';
COMMENT ON COLUMN retrieval_entity.projection_version IS
    'Version of the rules that built this data.';
COMMENT ON COLUMN retrieval_entity.lexical_text_a IS
    'Search text with the highest weight. Columns a to d go from the highest weight to the lowest.';
COMMENT ON COLUMN retrieval_entity.search_vector IS
    'Full text search value that PostgreSQL builds from the four lexical text columns.';
COMMENT ON COLUMN retrieval_entity.freshness_at IS
    'How new a News item is. Null for other types and for News without any publish time.';
COMMENT ON COLUMN retrieval_entity.semantic_state IS
    'State of the semantic data of this item: PENDING, READY or FAILED.';

CREATE TABLE retrieval_technical_expression
(
    id                     uuid        NOT NULL,
    content_id             uuid        NOT NULL,
    source_revision        bigint      NOT NULL,
    expression             text        NOT NULL,
    normalized_expression  text        NOT NULL,
    case_folded_expression text        NOT NULL,
    source_kind            varchar(16) NOT NULL,
    ordinal                integer     NOT NULL,

    CONSTRAINT pk_retrieval_technical_expression PRIMARY KEY (id),
    CONSTRAINT fk_retrieval_technical_expression_content_id FOREIGN KEY (content_id)
        REFERENCES content_item (id) ON DELETE CASCADE,
    CONSTRAINT uk_retrieval_technical_expression_source
        UNIQUE (content_id, source_revision, expression, source_kind),
    CONSTRAINT ck_retrieval_technical_expression_source_revision_positive
        CHECK ( source_revision >= 1 ),
    CONSTRAINT ck_retrieval_technical_expression_source_kind
        CHECK ( source_kind IN ('TITLE', 'HEADING', 'TOPIC', 'INLINE_CODE', 'CODE_BLOCK', 'BODY') ),
    CONSTRAINT ck_retrieval_technical_expression_expression_not_blank
        CHECK ( btrim(expression) <> '' ),
    CONSTRAINT ck_retrieval_technical_expression_normalized_not_blank
        CHECK ( btrim(normalized_expression) <> '' ),
    CONSTRAINT ck_retrieval_technical_expression_case_folded_not_blank
        CHECK ( btrim(case_folded_expression) <> '' ),
    CONSTRAINT ck_retrieval_technical_expression_ordinal CHECK ( ordinal >= 0 )
);

CREATE INDEX ix_retrieval_technical_expression_normalized
    ON retrieval_technical_expression (normalized_expression);
CREATE INDEX ix_retrieval_technical_expression_case_folded
    ON retrieval_technical_expression (case_folded_expression);

COMMENT ON TABLE retrieval_technical_expression IS
    'Technical expressions found in the own text of one content item, such as a class name or an annotation.';
COMMENT ON COLUMN retrieval_technical_expression.expression IS
    'Text as written in the content.';
COMMENT ON COLUMN retrieval_technical_expression.normalized_expression IS
    'Normalized text with the original letter case. Used for a same-case match.';
COMMENT ON COLUMN retrieval_technical_expression.case_folded_expression IS
    'Normalized text in lowercase. Used for a match that ignores case, also against Concept expressions.';
COMMENT ON COLUMN retrieval_technical_expression.source_kind IS
    'Part of the content where the expression was found.';
COMMENT ON COLUMN retrieval_technical_expression.ordinal IS
    'Position in the expression list of the item, starting at 0.';

CREATE TABLE retrieval_projection_job
(
    id                    uuid                     NOT NULL,
    content_id            uuid                     NOT NULL,
    target_revision       bigint                   NOT NULL,
    state                 varchar(16)              NOT NULL,
    attempt_count         integer                  NOT NULL,
    available_at          timestamp with time zone NOT NULL,
    lexical_activated_at  timestamp with time zone,
    semantic_completed_at timestamp with time zone,
    last_error_code       varchar(64),
    last_error_message    varchar(500),
    created_at            timestamp with time zone NOT NULL,
    started_at            timestamp with time zone,
    finished_at           timestamp with time zone,

    CONSTRAINT pk_retrieval_projection_job PRIMARY KEY (id),
    CONSTRAINT fk_retrieval_projection_job_content_id FOREIGN KEY (content_id)
        REFERENCES content_item (id) ON DELETE CASCADE,
    CONSTRAINT ck_retrieval_projection_job_target_revision_positive CHECK ( target_revision >= 1 ),
    CONSTRAINT ck_retrieval_projection_job_state
        CHECK ( state IN ('PENDING', 'RUNNING', 'COMPLETED', 'PARTIAL', 'FAILED', 'CANCELLED_STALE') ),
    CONSTRAINT ck_retrieval_projection_job_attempt_count CHECK ( attempt_count >= 0 )
);

CREATE INDEX ix_retrieval_projection_job_pending
    ON retrieval_projection_job (available_at, created_at, id) WHERE state = 'PENDING';
CREATE INDEX ix_retrieval_projection_job_running
    ON retrieval_projection_job (started_at, id) WHERE state = 'RUNNING';
CREATE INDEX ix_retrieval_projection_job_content_revision
    ON retrieval_projection_job (content_id, target_revision);

COMMENT ON TABLE retrieval_projection_job IS
    'Requests to rebuild the search data of one content item. A request is saved in the same transaction as the content change.';
COMMENT ON COLUMN retrieval_projection_job.target_revision IS
    'Content revision to build. A job for an older revision must not replace newer search data.';
COMMENT ON COLUMN retrieval_projection_job.attempt_count IS
    'Number of times a worker took this job.';
COMMENT ON COLUMN retrieval_projection_job.available_at IS
    'A worker may take a pending job at or after this time. A retry moves it forward.';

INSERT INTO retrieval_projection_job
    (id, content_id, target_revision, state, attempt_count, available_at, created_at)
SELECT gen_random_uuid(), id, revision, 'PENDING', 0, now(), now()
  FROM content_item;
