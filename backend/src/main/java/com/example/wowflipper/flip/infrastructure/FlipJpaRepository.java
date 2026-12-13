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
            ), eligible as materialized (
              select * from evaluated
              where history_days >= 3
                and expected_profit > 0
                and roi >= cast(:minimumRoi as numeric)
                and current_price <= maximum_purchase_price
                and not stale
                and (cast(:includeRisky as boolean) or available_quantity >= 10)
            ), totals as (
              select count(*) as total, coalesce(sum(expected_profit), 0)::bigint as total_expected_profit
              from eligible
            ), page as (
              select * from eligible
              order by expected_profit desc, item_key
              limit :limit offset :offset
            )
            select p.item_key as "itemKey", p.item_id as "itemId", p.item_name as "name",
                   p.class_id as "classId", p.class_name as "className", p.subclass_id as "subclassId",
                   p.subclass_name as "subclassName", p.quality as "quality", p.icon_file_id as "iconFileId",
                   p.available_quantity as "availableQuantity", p.current_price as "currentPriceCopper",
                   p.eligible_buyout_price as "currentBuyoutPriceCopper",
                   p.eligible_bid_price as "currentBidPriceCopper",
                   p.maximum_purchase_price as "maximumPurchasePriceCopper",
                   p.reference_price as "referencePriceCopper", p.net_sell_price as "netSellPriceCopper",
                   p.expected_profit as "expectedProfitCopper", p.roi as "roi", p.history_days as "historyDays",
                   p.completed_at as "scannedAt", true as "recommended", p.stale as "stale",
                   t.total as "total", t.total_expected_profit as "totalExpectedProfitCopper"
            from totals t left join page p on true
            order by p.expected_profit desc nulls last, p.item_key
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
