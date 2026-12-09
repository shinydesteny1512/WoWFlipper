ALTER TABLE snapshot_item
    ADD COLUMN bid_anomaly_type VARCHAR(20);

ALTER TABLE snapshot_item
    ADD CONSTRAINT ck_snapshot_item_bid_anomaly_type
        CHECK (bid_anomaly_type IS NULL OR bid_anomaly_type = 'HIGH_PRICE');

ALTER TABLE snapshot_item
    DROP CONSTRAINT IF EXISTS ck_snapshot_item_anomaly_reference,
    ADD CONSTRAINT ck_snapshot_item_anomaly_reference
        CHECK ((price_anomaly_type IS NULL AND bid_anomaly_type IS NULL AND history_anomaly_type IS NULL)
               = (anomaly_reference_price_copper IS NULL));

DROP INDEX ix_snapshot_item_price_anomaly;

CREATE INDEX ix_snapshot_item_price_anomaly
    ON snapshot_item (snapshot_id, price_anomaly_type, bid_anomaly_type)
    WHERE price_anomaly_type IS NOT NULL OR bid_anomaly_type IS NOT NULL OR excluded_history_point_count > 0;
