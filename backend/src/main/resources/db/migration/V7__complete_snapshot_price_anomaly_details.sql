ALTER TABLE snapshot_item
    ADD COLUMN history_anomaly_price_copper BIGINT,
    ADD COLUMN history_anomaly_day DATE;

ALTER TABLE snapshot_item
    ADD CONSTRAINT ck_snapshot_item_price_anomaly_type
        CHECK (price_anomaly_type IS NULL OR price_anomaly_type IN ('LOW_PRICE', 'HIGH_PRICE')),
    ADD CONSTRAINT ck_snapshot_item_history_anomaly_type
        CHECK (history_anomaly_type IS NULL OR history_anomaly_type IN ('LOW_PRICE', 'HIGH_PRICE')),
    ADD CONSTRAINT ck_snapshot_item_history_anomaly_consistency
        CHECK ((excluded_history_point_count = 0) = (history_anomaly_type IS NULL)),
    ADD CONSTRAINT ck_snapshot_item_history_anomaly_details
        CHECK ((excluded_history_point_count = 0 AND history_anomaly_price_copper IS NULL AND history_anomaly_day IS NULL)
               OR (excluded_history_point_count > 0 AND history_anomaly_price_copper > 0 AND history_anomaly_day IS NOT NULL));
