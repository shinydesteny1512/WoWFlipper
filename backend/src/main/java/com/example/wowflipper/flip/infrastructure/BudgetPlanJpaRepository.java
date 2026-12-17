package com.example.wowflipper.flip.infrastructure;

import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemId;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface BudgetPlanJpaRepository extends Repository<SnapshotItemEntity, SnapshotItemId> {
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
            ), ranked_levels as (
              select i.item_key, i.item_id, i.item_name, i.quality, i.icon_file_id,
                     i.available_quantity, s.completed_at, b.history_days,
                     round(b.median_low::numeric)::bigint as reference_price,
                     p.unit_buyout_price_copper, p.quantity as quantity_at_price,
                     row_number() over (partition by i.item_key
                       order by p.unit_buyout_price_copper, p.quantity desc) as price_rank
              from latest s
              join snapshot_item i on i.snapshot_id = s.snapshot_id
              join snapshot_buyout_price_level p
                on p.snapshot_id = i.snapshot_id and p.item_key = i.item_key
              join baseline b on b.item_key = i.item_key and b.history_days >= 3
              where i.available_quantity >= 10 and i.price_anomaly_type is null
                and s.completed_at >= cast(:staleBefore as timestamptz)
            ), priced as (
              select r.*,
                     floor(reference_price::numeric * cast(:sellPriceFactor as numeric))::bigint as net_sell_price
              from ranked_levels r
              where price_rank = 1
            ), evaluated as (
              select priced.*, net_sell_price - unit_buyout_price_copper as expected_profit,
                     (net_sell_price - unit_buyout_price_copper)::numeric
                       / unit_buyout_price_copper::numeric as roi
              from priced
            )
            select item_key as "itemKey", item_id as "itemId", item_name as "name",
                   quality as "quality", icon_file_id as "iconFileId",
                   unit_buyout_price_copper as "buyoutPriceCopper", quantity_at_price as "quantityAtPrice",
                   reference_price as "referencePriceCopper", net_sell_price as "netSellPriceCopper",
                   expected_profit as "expectedProfitCopper", roi as "roi", history_days as "historyDays",
                   completed_at as "scannedAt"
            from evaluated
            where expected_profit > 0 and roi >= cast(:minimumRoi as numeric)
            order by roi desc, expected_profit desc, item_key
            limit :limit
            """, nativeQuery = true)
    List<BudgetPlanCandidateRow> findCandidates(@Param("staleBefore") Instant staleBefore,
                                               @Param("sellPriceFactor") BigDecimal sellPriceFactor,
                                               @Param("minimumRoi") BigDecimal minimumRoi,
                                               @Param("limit") int limit);

    @Query(value = """
            select s.completed_at as "scannedAt",
                   exists(select 1 from snapshot_buyout_price_level p where p.snapshot_id = s.snapshot_id)
                       as "hasPriceLevels"
            from market_snapshot s
            order by s.completed_at desc
            limit 1
            """, nativeQuery = true)
    Optional<BudgetPlanSnapshotRow> findLatestSnapshotStatus();
}
