package com.example.wowflipper.market.infrastructure;

import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemId;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface MarketJpaRepository extends JpaRepository<SnapshotItemEntity, SnapshotItemId> {
    @Query(value = """
            select i.item_key as "itemKey", i.item_id as "itemId", i.item_name as "itemName",
                   i.class_id as "classId", i.class_name as "className", i.subclass_id as "subclassId",
                   i.subclass_name as "subclassName", i.quality as "quality", i.icon_file_id as "iconFileId",
                   i.unit_price_copper as "unitPriceCopper", i.buyout_price_copper as "buyoutPriceCopper",
                   i.bid_price_copper as "bidPriceCopper", i.available_quantity as "availableQuantity",
                   s.completed_at as "completedAt"
            from snapshot_item i join market_snapshot s on s.snapshot_id = i.snapshot_id
            where i.snapshot_id = (select snapshot_id from market_snapshot order by completed_at desc limit 1)
              and (:query is null or :query = '' or i.item_name ilike concat('%', :query, '%'))
              and (:classId is null or i.class_id = :classId)
              and (:subclassId is null or i.subclass_id = :subclassId)
            order by
              case when :sort = 'price_asc' then i.unit_price_copper end asc,
              case when :sort = 'price_desc' then i.unit_price_copper end desc,
              case when :sort = 'quantity_desc' then i.available_quantity end desc,
              lower(i.item_name) asc
            """,
            countQuery = """
                    select count(*) from snapshot_item i
                    where i.snapshot_id = (select snapshot_id from market_snapshot order by completed_at desc limit 1)
                      and (:query is null or :query = '' or i.item_name ilike concat('%', :query, '%'))
                      and (:classId is null or i.class_id = :classId)
                      and (:subclassId is null or i.subclass_id = :subclassId)
                    """, nativeQuery = true)
    Page<MarketRow> findLatestItems(@Param("query") String query, @Param("classId") Integer classId,
                                    @Param("subclassId") Integer subclassId, @Param("sort") String sort, Pageable pageable);

    @Query(value = """
            select i.snapshot_id as "snapshotId", i.item_id as "itemId"
            from snapshot_item i
            where i.snapshot_id = (select snapshot_id from market_snapshot order by completed_at desc limit 1)
              and i.item_id in (
                  select matching.item_id
                  from snapshot_item matching
                  where matching.snapshot_id = (select snapshot_id from market_snapshot order by completed_at desc limit 1)
                    and (:query is null or :query = '' or matching.item_name ilike concat('%', :query, '%'))
                    and (:classId is null or matching.class_id = :classId)
                    and (:subclassId is null or matching.subclass_id = :subclassId)
                  group by matching.item_id
              )
            group by i.snapshot_id, i.item_id
            order by
              case when :sort = 'price_asc' then min(i.unit_price_copper) end asc,
              case when :sort = 'price_desc' then min(i.unit_price_copper) end desc,
              case when :sort = 'quantity_desc' then sum(i.available_quantity) end desc,
              lower(min(i.item_name)) asc,
              i.item_id asc
            """,
            countQuery = """
                    select count(*) from (
                        select i.item_id
                        from snapshot_item i
                        where i.snapshot_id = (select snapshot_id from market_snapshot order by completed_at desc limit 1)
                          and (:query is null or :query = '' or i.item_name ilike concat('%', :query, '%'))
                          and (:classId is null or i.class_id = :classId)
                          and (:subclassId is null or i.subclass_id = :subclassId)
                        group by i.item_id
                    ) grouped_items
                    """, nativeQuery = true)
    Page<MarketGroupKey> findLatestItemGroups(@Param("query") String query, @Param("classId") Integer classId,
                                              @Param("subclassId") Integer subclassId, @Param("sort") String sort,
                                              Pageable pageable);

    @Query(value = """
            select i.item_key as "itemKey", i.item_id as "itemId", i.item_name as "itemName",
                   i.class_id as "classId", i.class_name as "className", i.subclass_id as "subclassId",
                   i.subclass_name as "subclassName", i.quality as "quality", i.icon_file_id as "iconFileId",
                   i.unit_price_copper as "unitPriceCopper", i.buyout_price_copper as "buyoutPriceCopper",
                   i.bid_price_copper as "bidPriceCopper", i.available_quantity as "availableQuantity",
                   s.completed_at as "completedAt"
            from snapshot_item i join market_snapshot s on s.snapshot_id = i.snapshot_id
            where i.snapshot_id = :snapshotId and i.item_id in (:itemIds)
            order by i.item_id, i.unit_price_copper, i.item_key
            """, nativeQuery = true)
    List<MarketRow> findItemsForGroups(@Param("snapshotId") String snapshotId,
                                      @Param("itemIds") Collection<Integer> itemIds);

    @Query(value = """
            select distinct class_id as "classId", class_name as "className",
                   subclass_id as "subclassId", subclass_name as "subclassName"
            from snapshot_item
            where snapshot_id = (select snapshot_id from market_snapshot order by completed_at desc limit 1)
            order by class_id, subclass_id
            """, nativeQuery = true)
    List<CategoryRow> findLatestCategories();

    @Query(value = """
            select i.item_key as "itemKey", i.item_id as "itemId", i.item_name as "itemName",
                   i.class_id as "classId", i.class_name as "className", i.subclass_id as "subclassId",
                   i.subclass_name as "subclassName", i.quality as "quality", i.icon_file_id as "iconFileId",
                   i.unit_price_copper as "unitPriceCopper", i.buyout_price_copper as "buyoutPriceCopper",
                   i.bid_price_copper as "bidPriceCopper", i.available_quantity as "availableQuantity",
                   s.completed_at as "completedAt"
            from snapshot_item i join market_snapshot s on s.snapshot_id = i.snapshot_id
            where i.snapshot_id = (select snapshot_id from market_snapshot order by completed_at desc limit 1)
              and i.item_key = :itemKey
            """, nativeQuery = true)
    Optional<MarketRow> findLatestItem(@Param("itemKey") String itemKey);

}
