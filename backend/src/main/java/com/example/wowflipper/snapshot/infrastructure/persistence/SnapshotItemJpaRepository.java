package com.example.wowflipper.snapshot.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface SnapshotItemJpaRepository extends JpaRepository<SnapshotItemEntity, SnapshotItemId>,
        SnapshotItemBatchOperations {

    @Query(value = """
            select item_key as "itemKey", item_id as "itemId", item_name as "name",
                   bid_anomaly_type as "bidAnomalyType", bid_price_copper as "bidPriceCopper",
                   price_anomaly_type as "priceAnomalyType", buyout_price_copper as "buyoutPriceCopper",
                   anomaly_reference_price_copper as "anomalyReferencePriceCopper",
                   history_anomaly_type as "historyAnomalyType",
                   excluded_history_point_count as "excludedHistoryPointCount",
                   history_anomaly_price_copper as "historyAnomalyPriceCopper",
                   history_anomaly_day as "historyAnomalyDay"
            from snapshot_item
            where snapshot_id = :snapshotId
              and (price_anomaly_type is not null or bid_anomaly_type is not null or excluded_history_point_count > 0)
            order by case when price_anomaly_type is not null then 0 else 1 end, item_name
            limit :limit
            """, nativeQuery = true)
    List<SnapshotPriceAnomalyRow> findPriceAnomalies(@Param("snapshotId") String snapshotId,
                                                    @Param("limit") int limit);

    @Query(value = """
            select count(*) from snapshot_item
            where snapshot_id = :snapshotId
              and (price_anomaly_type is not null or bid_anomaly_type is not null or excluded_history_point_count > 0)
            """, nativeQuery = true)
    long countPriceAnomalies(@Param("snapshotId") String snapshotId);
}
