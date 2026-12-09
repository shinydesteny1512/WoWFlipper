package com.example.wowflipper.crafting.infrastructure;

import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemId;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface CraftingMarketRepository extends Repository<SnapshotItemEntity, SnapshotItemId> {
    @Query(value = """
            select i.item_key as "itemKey", i.item_id as "itemId", i.item_name as "itemName",
                   i.buyout_price_copper as "buyoutPriceCopper", i.available_quantity as "availableQuantity",
                   s.completed_at as "completedAt"
            from snapshot_item i join market_snapshot s on s.snapshot_id = i.snapshot_id
            where i.snapshot_id = (select snapshot_id from market_snapshot order by completed_at desc limit 1)
              and i.item_id in (:itemIds)
            """, nativeQuery = true)
    List<CraftingMarketRow> findLatestItemsByItemIds(@Param("itemIds") Collection<Integer> itemIds);
}
