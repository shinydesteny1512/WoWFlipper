CREATE EXTENSION IF NOT EXISTS pg_trgm;

DROP INDEX ix_snapshot_item_name;
DROP INDEX ix_snapshot_item_category;

CREATE INDEX ix_snapshot_item_name_trgm
    ON snapshot_item USING gin (item_name gin_trgm_ops);

CREATE INDEX ix_snapshot_item_snapshot_name
    ON snapshot_item (snapshot_id, lower(item_name));

CREATE INDEX ix_snapshot_item_snapshot_category
    ON snapshot_item (snapshot_id, class_id, subclass_id);
