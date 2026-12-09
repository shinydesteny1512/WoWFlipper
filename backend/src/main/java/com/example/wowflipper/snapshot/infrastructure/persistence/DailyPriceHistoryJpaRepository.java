package com.example.wowflipper.snapshot.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DailyPriceHistoryJpaRepository extends JpaRepository<DailyPriceHistoryEntity, DailyPriceHistoryKey>,
        DailyPriceHistoryBatchOperations {
    @Query("select h from DailyPriceHistoryEntity h where h.id.realmId = :realmId and h.id.itemKey = :itemKey and h.id.priceDay = :day")
    Optional<DailyPriceHistoryEntity> findPrice(@Param("realmId") Long realmId,
                                                @Param("itemKey") String itemKey, @Param("day") LocalDate day);

    @Query(value = """
            select price_day as "day", min_price_copper as "minPriceCopper",
                   max_price_copper as "maxPriceCopper", available_quantity as "availableQuantity"
            from daily_price_history
            where realm_id = (select realm_id from market_snapshot order by completed_at desc limit 1)
              and item_key = :itemKey
            order by price_day
            """, nativeQuery = true)
    List<PriceHistoryProjection> findLatestHistory(@Param("itemKey") String itemKey);

    @Query(value = """
            select item_key as "itemKey", count(*) as "historyDays",
                   percentile_cont(0.5) within group (order by min_price_copper) as "medianPriceCopper"
            from daily_price_history
            where realm_id = :realmId and item_key in (:itemKeys)
              and price_day >= :fromDay and price_day < :toDay
            group by item_key
            """, nativeQuery = true)
    List<PriceBaselineProjection> findMedianPriceBaselines(@Param("realmId") Long realmId,
                                                            @Param("itemKeys") Collection<String> itemKeys,
                                                            @Param("fromDay") LocalDate fromDay,
                                                            @Param("toDay") LocalDate toDay);

    @Query(value = """
            select item_key as "itemKey", count(*) as "historyDays",
                   percentile_cont(0.5) within group (order by min_price_copper) as "medianPriceCopper"
            from daily_price_history
            where realm_id = (select realm_id from market_snapshot order by completed_at desc limit 1)
              and item_key in (:itemKeys) and price_day >= :fromDay and price_day < :toDay
            group by item_key
            """, nativeQuery = true)
    List<PriceBaselineProjection> findLatestMedianPriceBaselines(@Param("itemKeys") Collection<String> itemKeys,
                                                                  @Param("fromDay") LocalDate fromDay,
                                                                  @Param("toDay") LocalDate toDay);
}
