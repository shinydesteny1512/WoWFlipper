package com.example.wowflipper.snapshot.infrastructure.persistence;

import com.example.wowflipper.snapshot.domain.SnapshotExport.DailyPrice;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public class DailyPriceHistoryBatchOperationsImpl implements DailyPriceHistoryBatchOperations {
    private static final int BATCH_SIZE = 1_000;
    private static final String HISTORY_UPSERT = """
            INSERT INTO daily_price_history
                (realm_id, item_key, price_day, min_price_copper, max_price_copper, available_quantity)
            VALUES (?, ?, ?, ?, ?, ?)
            ON CONFLICT (realm_id, item_key, price_day) DO UPDATE SET
                min_price_copper = LEAST(daily_price_history.min_price_copper, EXCLUDED.min_price_copper),
                max_price_copper = GREATEST(daily_price_history.max_price_copper, EXCLUDED.max_price_copper),
                available_quantity = GREATEST(daily_price_history.available_quantity, EXCLUDED.available_quantity)
            """;
    private static final String HISTORY_DELETE = """
            DELETE FROM daily_price_history WHERE realm_id = ? AND item_key = ? AND price_day = ?
            """;

    private final JdbcTemplate jdbcTemplate;

    public DailyPriceHistoryBatchOperationsImpl(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void upsertBatch(Long realmId, List<DailyPrice> prices) {
        jdbcTemplate.batchUpdate(HISTORY_UPSERT, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(java.sql.PreparedStatement statement, int index) throws java.sql.SQLException {
                DailyPrice price = prices.get(index);
                statement.setLong(1, realmId);
                statement.setString(2, price.itemKey());
                statement.setDate(3, java.sql.Date.valueOf(price.day()));
                statement.setLong(4, price.minPriceCopper());
                statement.setLong(5, price.maxPriceCopper());
                statement.setLong(6, price.availableQuantity());
            }

            @Override
            public int getBatchSize() {
                return prices.size();
            }
        });
    }

    @Override
    @Transactional(propagation = Propagation.MANDATORY)
    public void deleteBatch(Long realmId, List<DailyPrice> prices) {
        for (int batchStart = 0; batchStart < prices.size(); batchStart += BATCH_SIZE) {
            int batchEnd = Math.min(batchStart + BATCH_SIZE, prices.size());
            deleteChunk(realmId, prices.subList(batchStart, batchEnd));
        }
    }

    private void deleteChunk(Long realmId, List<DailyPrice> prices) {
        jdbcTemplate.batchUpdate(HISTORY_DELETE, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(java.sql.PreparedStatement statement, int index) throws java.sql.SQLException {
                DailyPrice price = prices.get(index);
                statement.setLong(1, realmId);
                statement.setString(2, price.itemKey());
                statement.setDate(3, java.sql.Date.valueOf(price.day()));
            }

            @Override
            public int getBatchSize() {
                return prices.size();
            }
        });
    }
}
