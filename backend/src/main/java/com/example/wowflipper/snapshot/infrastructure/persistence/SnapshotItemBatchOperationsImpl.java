package com.example.wowflipper.snapshot.infrastructure.persistence;

import com.example.wowflipper.snapshot.domain.SnapshotExport.SnapshotItem;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.jspecify.annotations.NonNull;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

public class SnapshotItemBatchOperationsImpl implements SnapshotItemBatchOperations {
    private static final int ANOMALY_BATCH_SIZE = 1_000;
    private static final String APPLY_PRICE_ANOMALIES = """
            UPDATE snapshot_item
            SET bid_anomaly_type = ?, price_anomaly_type = ?, anomaly_reference_price_copper = ?,
                anomaly_history_days = ?, anomaly_low_threshold_copper = ?, anomaly_high_threshold_copper = ?,
                history_anomaly_type = ?, excluded_history_point_count = ?,
                history_anomaly_price_copper = ?, history_anomaly_day = ?
            WHERE snapshot_id = ? AND item_key = ?
            """;

    @PersistenceContext
    private EntityManager entityManager;
    private final JdbcTemplate jdbcTemplate;

    public SnapshotItemBatchOperationsImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void insertBatch(String snapshotId, List<SnapshotItem> items) {
        MarketSnapshotEntity snapshot = entityManager.getReference(MarketSnapshotEntity.class, snapshotId);
        for (SnapshotItem item : items) {
            entityManager.persist(new SnapshotItemEntity(snapshot, item.itemKey(), item.itemId(), item.name(),
                    item.classId(), item.className(), item.subclassId(), item.subclassName(), item.quality(),
                    item.iconFileId(), item.unitPriceCopper(), item.availableQuantity(),
                    item.buyoutPriceCopper(), item.bidPriceCopper(), item.bidAnomalyType(), item.priceAnomalyType(),
                    item.anomalyReferencePriceCopper(), item.anomalyHistoryDays(), item.anomalyLowThresholdCopper(),
                    item.anomalyHighThresholdCopper(), item.historyAnomalyType(), item.excludedHistoryPointCount(),
                    item.historyAnomalyPriceCopper(), item.historyAnomalyDay()));
        }
        entityManager.flush();
        entityManager.clear();
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void applyPriceAnomalies(String snapshotId, List<SnapshotItem> items) {
        List<SnapshotItem> anomalousItems = items.stream()
                .filter(item -> item.priceAnomalyType() != null || item.bidAnomalyType() != null
                        || item.excludedHistoryPointCount() > 0)
                .toList();
        if (anomalousItems.isEmpty()) return;

        for (int batchStart = 0; batchStart < anomalousItems.size(); batchStart += ANOMALY_BATCH_SIZE) {
            int batchEnd = Math.min(batchStart + ANOMALY_BATCH_SIZE, anomalousItems.size());
            applyAnomalyBatch(snapshotId, anomalousItems.subList(batchStart, batchEnd));
        }
    }

    private void applyAnomalyBatch(String snapshotId, List<SnapshotItem> anomalousItems) {
        jdbcTemplate.batchUpdate(APPLY_PRICE_ANOMALIES, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(@NonNull PreparedStatement statement, int index) throws SQLException {
                SnapshotItem item = anomalousItems.get(index);
                statement.setString(1, item.bidAnomalyType());
                statement.setString(2, item.priceAnomalyType());
                if (item.anomalyReferencePriceCopper() == null) statement.setNull(3, java.sql.Types.BIGINT);
                else statement.setLong(3, item.anomalyReferencePriceCopper());
                statement.setInt(4, item.anomalyHistoryDays());
                if (item.anomalyLowThresholdCopper() == null) statement.setNull(5, java.sql.Types.BIGINT);
                else statement.setLong(5, item.anomalyLowThresholdCopper());
                if (item.anomalyHighThresholdCopper() == null) statement.setNull(6, java.sql.Types.BIGINT);
                else statement.setLong(6, item.anomalyHighThresholdCopper());
                statement.setString(7, item.historyAnomalyType());
                statement.setInt(8, item.excludedHistoryPointCount());
                if (item.historyAnomalyPriceCopper() == null) statement.setNull(9, java.sql.Types.BIGINT);
                else statement.setLong(9, item.historyAnomalyPriceCopper());
                if (item.historyAnomalyDay() == null) statement.setNull(10, java.sql.Types.DATE);
                else statement.setDate(10, java.sql.Date.valueOf(item.historyAnomalyDay()));
                statement.setString(11, snapshotId);
                statement.setString(12, item.itemKey());
            }

            @Override
            public int getBatchSize() {
                return anomalousItems.size();
            }
        });
    }
}
