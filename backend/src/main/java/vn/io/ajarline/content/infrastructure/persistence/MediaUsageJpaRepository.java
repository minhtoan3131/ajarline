package vn.io.ajarline.content.infrastructure.persistence;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MediaUsageJpaRepository extends JpaRepository<MediaUsageEntity, MediaUsageId> {

    /**
     * Returns the ids of the images that the content item has in its Markdown.
     */
    @Query("select link.id.mediaId from MediaUsageEntity link where link.id.contentId = :contentId")
    List<UUID> findMediaIdsByContentId(@Param("contentId") UUID contentId);

    /**
     * Returns the content items that have the given images, with their titles, in one query.
     * An item in any status counts.
     */
    @Query("""
            select link.id.mediaId as mediaId, item.id as contentId, item.title as title
              from MediaUsageEntity link, ContentItemEntity item
             where item.id = link.id.contentId
               and link.id.mediaId in :mediaIds
             order by item.title, item.id
            """)
    List<BodyUsageRow> findBodyUsages(@Param("mediaIds") Collection<UUID> mediaIds);
}
