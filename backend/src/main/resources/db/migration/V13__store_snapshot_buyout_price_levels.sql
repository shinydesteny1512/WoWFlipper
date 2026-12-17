CREATE TABLE snapshot_buyout_price_level (
    snapshot_id VARCHAR(160) NOT NULL,
    item_key VARCHAR(200) NOT NULL,
    unit_buyout_price_copper BIGINT NOT NULL CHECK (unit_buyout_price_copper > 0),
    total_buyout_price_copper BIGINT NOT NULL CHECK (total_buyout_price_copper > 0),
    quantity BIGINT NOT NULL CHECK (quantity > 0),
    PRIMARY KEY (snapshot_id, item_key, unit_buyout_price_copper),
    CONSTRAINT fk_snapshot_buyout_price_level_item
        FOREIGN KEY (snapshot_id, item_key) REFERENCES snapshot_item (snapshot_id, item_key) ON DELETE CASCADE
);

