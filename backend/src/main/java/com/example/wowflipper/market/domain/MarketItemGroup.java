package com.example.wowflipper.market.domain;

import java.util.List;

public record MarketItemGroup(
        int itemId,
        String name,
        int classId,
        String className,
        int subclassId,
        String subclassName,
        Integer quality,
        Long iconFileId,
        long lowestPriceCopper,
        long availableQuantity,
        List<MarketItem> variants
) {
    public MarketItemGroup {
        variants = List.copyOf(variants);
    }
}
