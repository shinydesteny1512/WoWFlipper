ALTER TABLE snapshot_item
    ADD COLUMN anomaly_history_days INTEGER NOT NULL DEFAULT 0,
    ADD COLUMN anomaly_low_threshold_copper BIGINT,
    ADD COLUMN anomaly_high_threshold_copper BIGINT;
