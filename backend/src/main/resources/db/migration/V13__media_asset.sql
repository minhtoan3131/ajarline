CREATE TABLE media_asset
(
    id             uuid                     NOT NULL,
    sha256         varchar(64)              NOT NULL,
    kind           varchar(16)              NOT NULL,
    original_mime  varchar(40)              NOT NULL,
    width          integer                  NOT NULL,
    height         integer                  NOT NULL,
    bytes          bigint                   NOT NULL,
    variant_policy varchar(16)              NOT NULL,
    alt_default    varchar(300),
    credit         varchar(300),
    source_url     text,
    license        varchar(24)              NOT NULL,
    note           text,
    created_at     timestamp with time zone NOT NULL,
    updated_at     timestamp with time zone NOT NULL,

    CONSTRAINT pk_media_asset PRIMARY KEY (id),
    CONSTRAINT uk_media_asset_sha256 UNIQUE (sha256),
    CONSTRAINT ck_media_asset_sha256_format CHECK (sha256 ~ '^[0-9a-f]{64}$'),
    CONSTRAINT ck_media_asset_kind CHECK (kind IN ('RASTER', 'SVG')),
    CONSTRAINT ck_media_asset_license
        CHECK (license IN ('OWN', 'CC0', 'UNSPLASH', 'CC_BY', 'CC_BY_SA', 'PERMISSION')),
    CONSTRAINT ck_media_asset_size_positive CHECK (width > 0 AND height > 0 AND bytes > 0),
    CONSTRAINT ck_media_asset_source_url_https CHECK (source_url IS NULL OR source_url ~* '^https://'),
    CONSTRAINT ck_media_asset_attribution CHECK (
        license = 'OWN'
            OR (credit IS NOT NULL AND btrim(credit) <> ''
            AND source_url IS NOT NULL AND btrim(source_url) <> ''))
);

CREATE INDEX ix_media_asset_created_at_id
    ON media_asset (created_at DESC, id DESC);

COMMENT ON TABLE media_asset IS
    'Stores one uploaded image. The files are in the media store, named by sha256.';
COMMENT ON COLUMN media_asset.sha256 IS
    'SHA-256 of the original file, in lower case hex. Unique: the same image is stored once.';
COMMENT ON COLUMN media_asset.kind IS
    'RASTER or SVG.';
COMMENT ON COLUMN media_asset.width IS
    'Width after the EXIF rotation. For an SVG it comes from the viewBox.';
COMMENT ON COLUMN media_asset.height IS
    'Height after the EXIF rotation. For an SVG it comes from the viewBox.';
COMMENT ON COLUMN media_asset.variant_policy IS
    'Version of the rule that made the variants. The variant list is rebuilt from it and the width.';
COMMENT ON COLUMN media_asset.alt_default IS
    'A hint for alt text when the image is inserted. It does not replace the alt at the place of use.';
COMMENT ON COLUMN media_asset.credit IS
    'Text shown with the image. Required when the license is not OWN.';
COMMENT ON COLUMN media_asset.source_url IS
    'Page of the original image. Required when the license is not OWN.';
COMMENT ON CONSTRAINT ck_media_asset_attribution ON media_asset IS
    'Last guard of the license rule. The application checks it first and reports every field.';

CREATE TABLE media_deletion
(
    sha256     varchar(64)              NOT NULL,
    deleted_at timestamp with time zone NOT NULL,

    CONSTRAINT pk_media_deletion PRIMARY KEY (sha256)
);

COMMENT ON TABLE media_deletion IS
    'Marks when the row of an image was deleted, so the cleanup job knows when its files may go.';
COMMENT ON COLUMN media_deletion.deleted_at IS
    'Files of a deleted image stay on disk for 35 days after this time.';
