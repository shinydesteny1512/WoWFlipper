package com.example.wowflipper.snapshot.infrastructure.persistence;

import com.example.wowflipper.snapshot.domain.SnapshotExport.BuyoutPriceLevel;
import com.example.wowflipper.snapshot.domain.SnapshotExport.SnapshotItem;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.sql.PreparedStatement;
import java.sql.SQLException;

@Repository
public class SnapshotBuyoutPriceLevelBatchOperationsImpl implements SnapshotBuyoutPriceLevelBatchOperations {
    private static final int BATCH_SIZE = 1_000;
    private static final String INSERT_LEVEL = """
            INSERT INTO snapshot_buyout_price_level (
                snapshot_id, item_key, unit_buyout_price_copper, total_buyout_price_copper, quantity
            ) VALUES (?, ?, ?, ?, ?)
            """;

    private final JdbcTemplate jdbcTemplate;

    public SnapshotBuyoutPriceLevelBatchOperationsImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void insertBatch(String snapshotId, List<SnapshotItem> items) {
        List<PriceLevelRow> batch = new ArrayList<>(BATCH_SIZE);
        for (SnapshotItem item : items) {
            for (BuyoutPriceLevel level : item.buyoutPriceLevels()) {
                batch.add(new PriceLevelRow(snapshotId, item.itemKey(), level));
                if (batch.size() == BATCH_SIZE) {
                    flush(batch);
                }
            }
        }
        flush(batch);
    }

    private void flush(List<PriceLevelRow> batch) {
        if (batch.isEmpty()) return;
        jdbcTemplate.batchUpdate(INSERT_LEVEL, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement statement, int index) throws SQLException {
                PriceLevelRow row = batch.get(index);
                statement.setString(1, row.snapshotId());
                statement.setString(2, row.itemKey());
                statement.setLong(3, row.level().unitBuyoutPriceCopper());
                statement.setLong(4, row.level().totalBuyoutPriceCopper());
                statement.setLong(5, row.level().quantity());
            }

            @Override
            public int getBatchSize() {
                return batch.size();
            }
        });
        batch.clear();
    }

    private record PriceLevelRow(String snapshotId, String itemKey, BuyoutPriceLevel level) {
    }
}
