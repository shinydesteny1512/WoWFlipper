package com.example.wowflipper.market.infrastructure;

import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface LowBuyoutOpportunityJpaRepository extends JpaRepository<SnapshotItemEntity, SnapshotItemId> {
    @Query(value = """
            with latest as (
              select snapshot_id
              from market_snapshot
              order by completed_at desc, imported_at desc
              limit 1
            ), candidates as (
              select i.item_key, i.item_id, i.item_name, i.quality, i.icon_file_id,
                     i.available_quantity, i.buyout_price_copper, i.anomaly_reference_price_copper,
                     i.anomaly_history_days
              from latest s
              join snapshot_item i on i.snapshot_id = s.snapshot_id
              where i.price_anomaly_type = 'LOW_PRICE'
                and i.buyout_price_copper is not null
                and i.anomaly_reference_price_copper is not null
                and i.anomaly_history_days >= 3
            ), priced as (
              select candidates.*,
                     floor(anomaly_reference_price_copper::numeric * cast(:sellPriceFactor as numeric))::bigint
                         as net_sell_price_copper
              from candidates
            ), evaluated as (
              select priced.*,
                     net_sell_price_copper - buyout_price_copper as expected_profit_copper,
                     round((anomaly_reference_price_copper::numeric - buyout_price_copper::numeric)
                           / anomaly_reference_price_copper::numeric, 6) as discount_ratio,
                     round((net_sell_price_copper - buyout_price_copper)::numeric
                           / buyout_price_copper::numeric, 6) as roi
              from priced
            ), eligible as materialized (
              select * from evaluated where expected_profit_copper > 0
            ), totals as (
              select count(*) as total from eligible
            ), page as (
              select * from eligible
              order by expected_profit_copper desc, roi desc, buyout_price_copper, item_key
              limit :limit offset :offset
            )
            select p.item_key as "itemKey", p.item_id as "itemId", p.item_name as "name",
                   p.quality as "quality", p.icon_file_id as "iconFileId",
                   p.available_quantity as "availableQuantity", p.buyout_price_copper as "buyoutPriceCopper",
                   p.anomaly_reference_price_copper as "referencePriceCopper",
                   p.discount_ratio as "discountRatio", p.anomaly_history_days as "historyDays",
                   p.net_sell_price_copper as "netSellPriceCopper",
                   p.expected_profit_copper as "expectedProfitCopper", p.roi as "roi", t.total as "total"
            from totals t left join page p on true
            order by p.expected_profit_copper desc nulls last, p.roi desc nulls last,
                     p.buyout_price_copper, p.item_key
            """, nativeQuery = true)
    List<LowBuyoutOpportunityRow> findLatestLowBuyoutOpportunities(
            @Param("sellPriceFactor") BigDecimal sellPriceFactor,
            @Param("limit") int limit,
            @Param("offset") long offset);
}
