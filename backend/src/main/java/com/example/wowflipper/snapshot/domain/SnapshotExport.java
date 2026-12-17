package com.example.wowflipper.snapshot.domain;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record SnapshotExport(
        int schemaVersion,
        String snapshotId,
        String realm,
        String gameBuild,
        Instant completedAt,
        String scanType,
        List<SnapshotItem> items,
        List<DailyPrice> dailyPrices,
        List<CraftingProfession> professions
) {
    public SnapshotExport {
        items = items == null ? List.of() : List.copyOf(items);
        dailyPrices = dailyPrices == null ? List.of() : List.copyOf(dailyPrices);
        professions = professions == null ? List.of() : List.copyOf(professions);
    }

    public SnapshotExport(int schemaVersion, String snapshotId, String realm, String gameBuild,
                          Instant completedAt, String scanType, List<SnapshotItem> items,
                          List<DailyPrice> dailyPrices) {
        this(schemaVersion, snapshotId, realm, gameBuild, completedAt, scanType, items, dailyPrices, List.of());
    }

    public record CraftingProfession(int professionId, String name, List<CraftingRecipe> recipes) {
        public CraftingProfession {
            recipes = recipes == null ? List.of() : List.copyOf(recipes);
        }
    }

    public record CraftingRecipe(String recipeId, String name, int outputItemId, int outputQuantity,
                                 boolean supported, List<CraftingReagent> reagents) {
        public CraftingRecipe {
            reagents = reagents == null ? List.of() : List.copyOf(reagents);
        }
    }

    public record CraftingReagent(int itemId, int quantity) {
    }

    public record SnapshotItem(
            String itemKey,
            int itemId,
            String name,
            int classId,
            String className,
            int subclassId,
            String subclassName,
            Integer quality,
            Long iconFileId,
            long unitPriceCopper,
            long availableQuantity,
            Long buyoutPriceCopper,
            Long bidPriceCopper,
            String bidAnomalyType,
            String priceAnomalyType,
            Long anomalyReferencePriceCopper,
            int anomalyHistoryDays,
            Long anomalyLowThresholdCopper,
            Long anomalyHighThresholdCopper,
            String historyAnomalyType,
            int excludedHistoryPointCount,
            Long historyAnomalyPriceCopper,
            LocalDate historyAnomalyDay,
            List<BuyoutPriceLevel> buyoutPriceLevels
    ) {
        public SnapshotItem {
            buyoutPriceLevels = buyoutPriceLevels == null ? List.of() : List.copyOf(buyoutPriceLevels);
        }

        public SnapshotItem(String itemKey, int itemId, String name, int classId, String className,
                            int subclassId, String subclassName, Integer quality, Long iconFileId,
                            long unitPriceCopper, long availableQuantity, Long buyoutPriceCopper, Long bidPriceCopper) {
            this(itemKey, itemId, name, classId, className, subclassId, subclassName, quality, iconFileId,
                    unitPriceCopper, availableQuantity, buyoutPriceCopper, bidPriceCopper, List.of());
        }

        public SnapshotItem(String itemKey, int itemId, String name, int classId, String className,
                            int subclassId, String subclassName, Integer quality, Long iconFileId,
                            long unitPriceCopper, long availableQuantity, Long buyoutPriceCopper, Long bidPriceCopper,
                            List<BuyoutPriceLevel> buyoutPriceLevels) {
            this(itemKey, itemId, name, classId, className, subclassId, subclassName, quality, iconFileId,
                    unitPriceCopper, availableQuantity, buyoutPriceCopper, bidPriceCopper, null, null, null, 0,
                    null, null, null, 0, null, null, buyoutPriceLevels);
        }

        public SnapshotItem(String itemKey, int itemId, String name, int classId, String className,
                            int subclassId, String subclassName, Integer quality,
                            long unitPriceCopper, long availableQuantity) {
            this(itemKey, itemId, name, classId, className, subclassId, subclassName, quality,
                    null, unitPriceCopper, availableQuantity, unitPriceCopper,
                    null, null, null, null, 0, null, null, null, 0, null, null, List.of());
        }

        public SnapshotItem(String itemKey, int itemId, String name, int classId, String className,
                            int subclassId, String subclassName, Integer quality, Long iconFileId,
                            long unitPriceCopper, long availableQuantity) {
            this(itemKey, itemId, name, classId, className, subclassId, subclassName, quality,
                    iconFileId, unitPriceCopper, availableQuantity, unitPriceCopper,
                    null, null, null, null, 0, null, null, null, 0, null, null, List.of());
        }

        public SnapshotItem withPriceAnomalies(String buyoutAnomalyType, String bidAnomalyType, Long referencePrice,
                                               int historyDays, Long lowThreshold, Long highThreshold,
                                               String historyType, int excludedHistoryCount,
                                               Long historyAnomalyPrice, LocalDate historyAnomalyDay) {
            return new SnapshotItem(itemKey, itemId, name, classId, className, subclassId, subclassName,
                    quality, iconFileId, unitPriceCopper, availableQuantity, buyoutPriceCopper, bidPriceCopper,
                    bidAnomalyType, buyoutAnomalyType, referencePrice, historyDays, lowThreshold, highThreshold,
                    historyType, excludedHistoryCount,
                    historyAnomalyPrice, historyAnomalyDay, buyoutPriceLevels);
        }
    }

    public record BuyoutPriceLevel(long unitBuyoutPriceCopper, long totalBuyoutPriceCopper, long quantity) {
    }

    public record DailyPrice(
            String itemKey,
            LocalDate day,
            long minPriceCopper,
            long maxPriceCopper,
            long availableQuantity
    ) {
    }
}
