package com.example.wowflipper.market.application;

import com.example.wowflipper.market.domain.MarketCategory;
import com.example.wowflipper.market.domain.MarketItem;
import com.example.wowflipper.market.domain.MarketItemGroup;
import com.example.wowflipper.market.domain.PriceHistoryPoint;
import com.example.wowflipper.market.infrastructure.MarketJpaRepository;
import com.example.wowflipper.market.infrastructure.MarketRow;
import com.example.wowflipper.market.infrastructure.BattleNetItemMediaResolver;
import com.example.wowflipper.snapshot.infrastructure.persistence.DailyPriceHistoryJpaRepository;
import com.example.wowflipper.shared.ApplicationException;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MarketQueryService {
    private final MarketJpaRepository market;
    private final DailyPriceHistoryJpaRepository history;
    private final BattleNetItemMediaResolver blizzardMetadata;

    private MarketItem toItem(MarketRow row) {
        var metadata = blizzardMetadata.resolveItemMetadata(row.getItemId()).orElse(null);
        String itemName = preferred(metadata == null ? null : metadata.name(), row.getItemName());
        int classId = metadata != null && metadata.itemClass() != null ? metadata.itemClass().id() : row.getClassId();
        String className = preferred(metadata == null || metadata.itemClass() == null
                ? null : metadata.itemClass().name(), row.getClassName());
        int subclassId = metadata != null && metadata.itemSubclass() != null
                ? metadata.itemSubclass().id() : row.getSubclassId();
        String subclassName = preferred(metadata == null || metadata.itemSubclass() == null
                ? null : metadata.itemSubclass().name(), row.getSubclassName());
        return new MarketItem(row.getItemKey(), row.getItemId(), itemName, classId,
                className, subclassId, subclassName, row.getQuality(),
                row.getUnitPriceCopper(), row.getAvailableQuantity(), row.getCompletedAt(), row.getIconFileId(),
                row.getBuyoutPriceCopper(), row.getBidPriceCopper());
    }

    private String preferred(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    public List<MarketCategory> categories() {
        return market.findLatestCategories().stream()
                .map(row -> blizzardMetadata.resolveCategoryMetadata(row.getClassId(), row.getSubclassId())
                        .map(metadata -> new MarketCategory(metadata.classId(), metadata.className(),
                                metadata.subclassId(), metadata.subclassName()))
                        .orElseGet(() -> new MarketCategory(row.getClassId(), row.getClassName(),
                                row.getSubclassId(), row.getSubclassName())))
                .toList();
    }

    public ItemPage items(String query, Integer classId, Integer subclassId, String sort, int page, int size) {
        validatePaging(page, size);
        var results = market.findLatestItems(query, classId, subclassId, sort, PageRequest.of(page, size));
        return new ItemPage(results.getContent().stream().map(this::toItem).toList(),
                page, size, results.getTotalElements());
    }

    public ItemGroupPage itemGroups(String query, Integer classId, Integer subclassId,
                                    String sort, int page, int size) {
        validatePaging(page, size);
        var groupKeys = market.findLatestItemGroups(query, classId, subclassId, sort,
                PageRequest.of(page, size));
        if (groupKeys.isEmpty()) return new ItemGroupPage(List.of(), page, size, groupKeys.getTotalElements());

        var firstKey = groupKeys.getContent().getFirst();
        var itemIds = groupKeys.getContent().stream().map(key -> key.getItemId()).toList();
        Map<Integer, List<MarketItem>> variantsByItemId = market
                .findItemsForGroups(firstKey.getSnapshotId(), itemIds).stream()
                .map(this::toItem)
                .collect(Collectors.groupingBy(MarketItem::itemId));

        List<MarketItemGroup> groups = groupKeys.getContent().stream()
                .map(key -> Map.entry(key.getItemId(), variantsByItemId.getOrDefault(key.getItemId(), List.of())))
                .filter(entry -> !entry.getValue().isEmpty())
                .map(entry -> createGroup(entry.getKey(), entry.getValue()))
                .toList();
        return new ItemGroupPage(groups, page, size, groupKeys.getTotalElements());
    }

    private MarketItemGroup createGroup(int itemId, List<MarketItem> variants) {
        MarketItem representative = variants.getFirst();
        long lowestPrice = variants.stream().mapToLong(MarketItem::unitPriceCopper).min().orElseThrow();
        long availableQuantity = variants.stream().mapToLong(MarketItem::availableQuantity).sum();
        return new MarketItemGroup(itemId, representative.name(), representative.classId(), representative.className(),
                representative.subclassId(), representative.subclassName(), representative.quality(),
                representative.iconFileId(), lowestPrice, availableQuantity, variants);
    }

    private void validatePaging(int page, int size) {
        if (page < 0 || size < 1 || size > 500) {
            throw new ApplicationException(ApplicationException.Code.BAD_REQUEST,
                    "page must be non-negative and size must be 1..500");
        }
    }

    public MarketItem item(String itemKey) {
        return market.findLatestItem(itemKey).map(this::toItem)
                .orElseThrow(() -> new ApplicationException(ApplicationException.Code.NOT_FOUND, "Item not found"));
    }

    public List<PriceHistoryPoint> history(String itemKey) {
        if (market.findLatestItem(itemKey).isEmpty()) {
            throw new ApplicationException(ApplicationException.Code.NOT_FOUND, "Item not found");
        }
        return history.findLatestHistory(itemKey).stream()
                .map(row -> new PriceHistoryPoint(row.getDay(), row.getMinPriceCopper(),
                        row.getMaxPriceCopper(), row.getAvailableQuantity())).toList();
    }

    public record ItemPage(List<MarketItem> items, int page, int size, long total) {
    }

    public record ItemGroupPage(List<MarketItemGroup> groups, int page, int size, long total) {
    }
}
