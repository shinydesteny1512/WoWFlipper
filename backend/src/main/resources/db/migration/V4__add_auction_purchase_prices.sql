ALTER TABLE snapshot_item
    ADD COLUMN buyout_price_copper BIGINT,
    ADD COLUMN bid_price_copper BIGINT;

UPDATE snapshot_item
SET buyout_price_copper = unit_price_copper;

ALTER TABLE snapshot_item
    ADD CONSTRAINT ck_snapshot_item_buyout_positive
        CHECK (buyout_price_copper IS NULL OR buyout_price_copper > 0),
    ADD CONSTRAINT ck_snapshot_item_bid_positive
        CHECK (bid_price_copper IS NULL OR bid_price_copper > 0);
