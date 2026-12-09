package com.example.wowflipper.market.domain;

public record MarketItem(
        String itemKey,
        int itemId,
        String name,
        int classId,
        String className,
        int subclassId,
        String subclassName,
        Integer quality,
        long unitPriceCopper,
        long availableQuantity,
        java.time.Instant scannedAt,
        Long iconFileId,
        Long buyoutPriceCopper,
        Long bidPriceCopper
) {
    public MarketItem(String itemKey, int itemId, String name, int classId, String className,
                      int subclassId, String subclassName, Integer quality, long unitPriceCopper,
                      long availableQuantity, java.time.Instant scannedAt) {
        this(itemKey, itemId, name, classId, className, subclassId, subclassName, quality,
                unitPriceCopper, availableQuantity, scannedAt, null, unitPriceCopper, null);
    }

    public MarketItem(String itemKey, int itemId, String name, int classId, String className,
                      int subclassId, String subclassName, Integer quality, long unitPriceCopper,
                      long availableQuantity, java.time.Instant scannedAt, Long iconFileId) {
        this(itemKey, itemId, name, classId, className, subclassId, subclassName, quality,
                unitPriceCopper, availableQuantity, scannedAt, iconFileId, unitPriceCopper, null);
    }
}
