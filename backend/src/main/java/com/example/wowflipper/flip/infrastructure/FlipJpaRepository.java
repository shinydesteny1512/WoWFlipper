package com.example.wowflipper.flip.infrastructure;

import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface FlipJpaRepository extends JpaRepository<SnapshotItemEntity, SnapshotItemId> {
    @Query(value = """
            with latest as (
              select snapshot_id, realm_id, completed_at, completed_at::date as scan_day
              from market_snapshot order by completed_at desc limit 1
            ), baseline as (
              select h.item_key, count(*) as history_days,
                     percentile_cont(0.5) within group (order by h.min_price_copper) as median_low
              from daily_price_history h cross join latest s
              where h.realm_id = s.realm_id and h.price_day >= s.scan_day - 7 and h.price_day < s.scan_day
              group by h.item_key
            ), valued as (
              select i.item_key, i.item_id, i.item_name, i.class_id, i.class_name, i.subclass_id,
                     i.subclass_name, i.quality, i.icon_file_id, i.available_quantity,
                     i.unit_price_copper, i.buyout_price_copper, i.bid_price_copper,
                     i.price_anomaly_type, i.bid_anomaly_type,
                     s.completed_at, coalesce(b.history_days, 0) as history_days,
                     round(b.median_low::numeric)::bigint as reference_price
              from latest s join snapshot_item i on i.snapshot_id = s.snapshot_id
              left join baseline b on b.item_key = i.item_key
            ), priced as (
              select valued.*,
                     floor(reference_price::numeric * cast(:sellPriceFactor as numeric))::bigint as net_sell_price,
                     floor(reference_price::numeric * cast(:sellPriceFactor as numeric)
                           / (1 + cast(:minimumRoi as numeric)))::bigint as maximum_purchase_price,
                     case when price_anomaly_type is null then buyout_price_copper end as eligible_buyout_price,
                     case when bid_anomaly_type is null then bid_price_copper end as eligible_bid_price,
                     least(coalesce(case when price_anomaly_type is null then buyout_price_copper end, 9000000000000000000),
                           coalesce(case when bid_anomaly_type is null then bid_price_copper end, 9000000000000000000))::bigint as current_price
              from valued
            ), evaluated as (
              select priced.*,
                     net_sell_price - current_price as expected_profit,
                     round((net_sell_price - current_price)::numeric / current_price::numeric, 6) as roi,
                     completed_at < cast(:staleBefore as timestamptz) as stale
              from priced
            ), eligible as (
              select * from evaluated
              where history_days >= 3
                and expected_profit > 0
                and roi >= cast(:minimumRoi as numeric)
                and current_price <= maximum_purchase_price
                and not stale
                and (cast(:includeRisky as boolean) or available_quantity >= 10)
            )
            select item_key as "itemKey", item_id as "itemId", item_name as "name",
                   class_id as "classId", class_name as "className", subclass_id as "subclassId",
                   subclass_name as "subclassName", quality as "quality", icon_file_id as "iconFileId",
                   available_quantity as "availableQuantity", current_price as "currentPriceCopper",
                   eligible_buyout_price as "currentBuyoutPriceCopper",
                   eligible_bid_price as "currentBidPriceCopper",
                   maximum_purchase_price as "maximumPurchasePriceCopper",
                   reference_price as "referencePriceCopper", net_sell_price as "netSellPriceCopper",
                   expected_profit as "expectedProfitCopper", roi as "roi", history_days as "historyDays",
                   completed_at as "scannedAt", true as "recommended", stale as "stale",
                   count(*) over() as "total", coalesce(sum(expected_profit) over(), 0)::bigint as "totalExpectedProfitCopper"
            from eligible
            order by expected_profit desc, item_key
            limit :limit offset :offset
            """, nativeQuery = true)
    List<FlipPageRow> findLatestFlipPage(
            @Param("sellPriceFactor") BigDecimal sellPriceFactor,
            @Param("minimumRoi") BigDecimal minimumRoi,
            @Param("staleBefore") Instant staleBefore,
            @Param("includeRisky") boolean includeRisky,
            @Param("limit") int limit,
            @Param("offset") long offset
    );
}
