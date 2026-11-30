-- Content that already has search data has no passages yet, so it is built again.
-- The content revision does not change. Content without search data already has its
-- own job.
INSERT INTO retrieval_projection_job
    (id, content_id, target_revision, state, attempt_count, available_at, created_at)
SELECT gen_random_uuid(), item.id, item.revision, 'PENDING', 0, now(), now()
  FROM content_item item
  JOIN retrieval_entity search ON search.content_id = item.id;
