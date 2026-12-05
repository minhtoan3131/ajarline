ALTER TABLE content_item
    ADD COLUMN cover_media_id uuid,
    ADD CONSTRAINT fk_content_item_cover_media
        FOREIGN KEY (cover_media_id) REFERENCES media_asset (id) ON DELETE RESTRICT;

CREATE INDEX ix_content_item_cover_media_id
    ON content_item (cover_media_id);

COMMENT ON COLUMN content_item.cover_media_id IS
    'The cover image of the item. Null means no own cover. Only Series and News use it today.';
COMMENT ON CONSTRAINT fk_content_item_cover_media ON content_item IS
    'Last guard of the cover. An image that is a cover cannot be deleted, and a cover cannot point to a missing image.';

ALTER TABLE topic
    ADD COLUMN picture_media_id uuid,
    ADD CONSTRAINT fk_topic_picture_media
        FOREIGN KEY (picture_media_id) REFERENCES media_asset (id) ON DELETE RESTRICT;

CREATE INDEX ix_topic_picture_media_id
    ON topic (picture_media_id);

COMMENT ON COLUMN topic.picture_media_id IS
    'The picture of the Topic. Null means the Topic uses the template picture of the app.';
COMMENT ON CONSTRAINT fk_topic_picture_media ON topic IS
    'Last guard of the picture. An image that is a Topic picture cannot be deleted.';
