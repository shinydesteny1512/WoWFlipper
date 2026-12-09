ALTER TABLE snapshot_item
    ADD COLUMN price_anomaly_type VARCHAR(20),
    ADD COLUMN anomaly_reference_price_copper BIGINT,
    ADD COLUMN history_anomaly_type VARCHAR(20),
    ADD COLUMN excluded_history_point_count INTEGER NOT NULL DEFAULT 0;

ALTER TABLE snapshot_item
    ADD CONSTRAINT ck_snapshot_item_history_anomaly_count
        CHECK (excluded_history_point_count >= 0);

CREATE INDEX ix_snapshot_item_price_anomaly
    ON snapshot_item (snapshot_id, price_anomaly_type)
    WHERE price_anomaly_type IS NOT NULL OR excluded_history_point_count > 0;
