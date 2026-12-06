CREATE TABLE media_usage
(
    media_id   uuid NOT NULL,
    content_id uuid NOT NULL,

    CONSTRAINT pk_media_usage PRIMARY KEY (media_id, content_id),
    CONSTRAINT fk_media_usage_media
        FOREIGN KEY (media_id) REFERENCES media_asset (id) ON DELETE RESTRICT,
    CONSTRAINT fk_media_usage_content
        FOREIGN KEY (content_id) REFERENCES content_item (id) ON DELETE CASCADE
);

CREATE INDEX ix_media_usage_content
    ON media_usage (content_id);

COMMENT ON TABLE media_usage IS
    'Tells which content item has an image in its Markdown. One row for each different image.';
COMMENT ON COLUMN media_usage.content_id IS
    'The content item that owns the Markdown: an Article, a News item, a Series or a Module.';
COMMENT ON CONSTRAINT fk_media_usage_media ON media_usage IS
    'Last guard of the Markdown images. An image that is in a text cannot be deleted, and a text cannot keep a missing image.';
COMMENT ON CONSTRAINT fk_media_usage_content ON media_usage IS
    'Deleting a content item removes its rows. The images stay in the library.';
COMMENT ON INDEX ix_media_usage_content IS
    'Reads the images of one content item. The primary key already starts with media_id, so it serves the reverse read.';
