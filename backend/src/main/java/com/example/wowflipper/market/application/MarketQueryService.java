package com.example.wowflipper.market.application;

import com.example.wowflipper.market.domain.MarketCategory;
import com.example.wowflipper.market.domain.MarketItem;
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
        if (page < 0 || size < 1 || size > 500) {
            throw new ApplicationException(ApplicationException.Code.BAD_REQUEST,
                    "page must be non-negative and size must be 1..500");
        }
        var results = market.findLatestItems(query, classId, subclassId, sort, PageRequest.of(page, size));
        return new ItemPage(results.getContent().stream().map(this::toItem).toList(),
                page, size, results.getTotalElements());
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
}
