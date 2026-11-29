package vn.io.ajarline.content.infrastructure.persistence;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import vn.io.ajarline.content.contract.ContentType;
import vn.io.ajarline.content.contract.ProjectionTarget;
import vn.io.ajarline.content.contract.PublicationStatus;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ContentItemJpaRepository extends JpaRepository<ContentItemEntity, UUID> {

    Optional<ContentItemEntity> findByTypeAndSlugAndStatus(
            ContentType type,
            String slug,
            PublicationStatus status
    );

    /**
     * Returns the id of the item with this type and slug. The pair is unique.
     */
    @Query("select item.id from ContentItemEntity item where item.type = :type and item.slug = :slug")
    Optional<UUID> findIdByTypeAndSlug(@Param("type") ContentType type, @Param("slug") String slug);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select item from ContentItemEntity item where item.id = :id")
    Optional<ContentItemEntity> findByIdForUpdate(@Param("id") UUID id);

    /**
     * Returns the revision of the item. No entity is loaded.
     */
    @Query("select item.revision from ContentItemEntity item where item.id = :id")
    Optional<Long> findRevisionById(@Param("id") UUID id);

    /**
     * Locks the row, then returns its revision. No entity is loaded. After a wait for
     * another writer, the result is the revision that writer saved.
     */
    @Query(value = """
            SELECT revision FROM content_item
             WHERE id = :id
               FOR NO KEY UPDATE
            """, nativeQuery = true)
    Optional<Long> findRevisionByIdForNoKeyUpdate(@Param("id") UUID id);

    /**
     * Advances the revision of the listed items in one statement. The
     * statement takes row locks, so a concurrent Article save waits for it.
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update ContentItemEntity item
               set item.revision = item.revision + 1,
                   item.updatedAt = :changedAt
             where item.id in :ids
            """)
    int advanceRevisions(@Param("ids") Collection<UUID> ids, @Param("changedAt") Instant changedAt);

    /**
     * Returns the id and the current revision of the listed items. Ids that match no item
     * give no result. No entity is loaded.
     */
    @Query("""
            select new vn.io.ajarline.content.contract.ProjectionTarget(item.id, item.revision)
              from ContentItemEntity item
             where item.id in :ids
            """)
    List<ProjectionTarget> findProjectionTargets(@Param("ids") Collection<UUID> ids);

    /**
     * Returns the id and the type of the items, among the given ones, in the given status.
     */
    @Query("""
            select item.id as id, item.type as contentType from ContentItemEntity item
             where item.id in :ids
               and item.status = :status
            """)
    List<PublishedIdRow> findIdsAndTypesWithStatus(
            @Param("ids") Collection<UUID> ids,
            @Param("status") PublicationStatus status);

    /**
     * Returns the id and the type of every item of the given types in the given status.
     * The types must not be empty.
     */
    @Query("""
            select item.id as id, item.type as contentType from ContentItemEntity item
             where item.status = :status
               and item.type in :types
            """)
    List<PublishedIdRow> findIdsAndTypesWithStatusAndTypeIn(
            @Param("status") PublicationStatus status,
            @Param("types") Collection<ContentType> types);

    /**
     * Returns one window of items in the given status, in the public browse
     * order described by PublicContentQuery#findPublicPage. The type rank is
     * written for every public type; the database decides which types can
     * exist.
     */
    @Query(value = """
            SELECT * FROM content_item item
             WHERE item.id IN (:ids)
               AND item.status = :status
               AND item.type IN (:types)
             ORDER BY CASE item.type
                          WHEN 'SERIES' THEN 0
                          WHEN 'MODULE' THEN 1
                          WHEN 'ARTICLE' THEN 2
                          ELSE 3
                      END,
                      CASE WHEN item.type = 'NEWS' THEN NULL ELSE item.title END,
                      CASE WHEN item.type = 'NEWS' THEN item.published_at END DESC,
                      item.id
             LIMIT :limit OFFSET :offset
            """, nativeQuery = true)
    List<ContentItemEntity> findWindowWithStatus(
            @Param("ids") Collection<UUID> ids,
            @Param("status") String status,
            @Param("types") Collection<String> types,
            @Param("limit") int limit,
            @Param("offset") long offset);

    /**
     * Returns one window of items of the given type and status, ordered by
     * title and then by id. Filtering and ordering happen before the window is
     * cut, so the same data always gives the same pages.
     */
    @Query(value = """
            SELECT * FROM content_item item
             WHERE item.type = :type
               AND item.status = :status
             ORDER BY item.title, item.id
             LIMIT :limit OFFSET :offset
            """, nativeQuery = true)
    List<ContentItemEntity> findWindowOfTypeWithStatus(
            @Param("type") String type,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") long offset);

    /**
     * Returns one window of items of the given type and status, newest published first and then
     * by id. Filtering and ordering happen before the window is cut. The order must stay the
     * same as the News order of {@link #findWindowWithStatus}.
     */
    @Query(value = """
            SELECT * FROM content_item item
             WHERE item.type = :type
               AND item.status = :status
             ORDER BY item.published_at DESC, item.id
             LIMIT :limit OFFSET :offset
            """, nativeQuery = true)
    List<ContentItemEntity> findWindowOfTypeWithStatusNewestFirst(
            @Param("type") String type,
            @Param("status") String status,
            @Param("limit") int limit,
            @Param("offset") long offset);

    /**
     * Same as {@link #findWindowOfTypeWithStatus}, but leaves out the given ids.
     * The ids must not be empty, because an empty list is not valid in this SQL.
     */
    @Query(value = """
            SELECT * FROM content_item item
             WHERE item.type = :type
               AND item.status = :status
               AND item.id NOT IN (:excludedIds)
             ORDER BY item.title, item.id
             LIMIT :limit OFFSET :offset
            """, nativeQuery = true)
    List<ContentItemEntity> findWindowOfTypeWithStatusExcludingIds(
            @Param("type") String type,
            @Param("status") String status,
            @Param("excludedIds") Collection<UUID> excludedIds,
            @Param("limit") int limit,
            @Param("offset") long offset);

    /**
     * Returns one window of the content index. The text filter is a literal, case-insensitive
     * search in the title or the slug. An empty text matches every item. Ordering and paging
     * run after filtering, so the same data always gives the same pages.
     */
    @Query(value = """
            SELECT * FROM content_item item
             WHERE item.type IN (:types)
               AND item.status IN (:statuses)
               AND (position(lower(:q) in lower(item.title)) > 0
                    OR position(lower(:q) in lower(item.slug)) > 0)
             ORDER BY item.updated_at DESC, item.id ASC
             LIMIT :limit OFFSET :offset
            """, nativeQuery = true)
    List<ContentItemEntity> findIndexWindow(
            @Param("types") Collection<String> types,
            @Param("statuses") Collection<String> statuses,
            @Param("q") String q,
            @Param("limit") int limit,
            @Param("offset") long offset);

    /**
     * Returns the ids of the published items of the given types that match the words of the
     * query, best match first. At most {@code limit} ids are returned. A query with no word
     * returns no id. Whether an item is public is not checked here.
     */
    @Query(value = """
            WITH terms AS (
                SELECT DISTINCT word
                  FROM regexp_split_to_table(
                           lower(unaccent(CAST(:query AS text))), '[^a-z0-9]+') AS word
                 WHERE length(word) > 1
            ),
            needed AS (
                SELECT (count(*) + 1) / 2 AS hits FROM terms
            ),
            docs AS (
                SELECT item.id AS id,
                       item.published_at AS published_at,
                       lower(unaccent(item.title)) AS title,
                       lower(unaccent(coalesce(item.summary, ''))) AS summary,
                       lower(unaccent(coalesce(article.body_markdown, news.body_markdown, ''))) AS body
                  FROM content_item item
                  LEFT JOIN article ON article.content_id = item.id
                  LEFT JOIN news ON news.content_id = item.id
                 WHERE item.status = 'PUBLISHED'
                   AND item.type IN (:types)
            ),
            matches AS (
                SELECT docs.id AS id,
                       docs.published_at AS published_at,
                       CASE WHEN docs.title ~ ('\\m' || terms.word || '\\M') THEN 3
                            WHEN docs.summary ~ ('\\m' || terms.word || '\\M') THEN 2
                            WHEN docs.body ~ ('\\m' || terms.word || '\\M') THEN 1
                            ELSE 0
                       END AS score
                  FROM docs
                 CROSS JOIN terms
            )
            SELECT matches.id
              FROM matches
             GROUP BY matches.id, matches.published_at
            HAVING count(*) FILTER (WHERE matches.score > 0) >= (SELECT hits FROM needed)
             ORDER BY sum(matches.score) DESC, matches.published_at DESC, matches.id
             LIMIT :limit
            """, nativeQuery = true)
    List<UUID> findRankedTextMatches(
            @Param("query") String query,
            @Param("types") Collection<String> types,
            @Param("limit") int limit);
}
