package com.example.wowflipper.snapshot.application;

import com.example.wowflipper.snapshot.domain.SnapshotExport;

import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class SnapshotValidation {
    private static final int MAX_ITEMS = 500_000;
    private static final int MAX_BUYOUT_PRICE_LEVELS = 2_000_000;
    private static final Instant EARLIEST_SUPPORTED = Instant.parse("2020-01-01T00:00:00Z");

    public void validate(SnapshotExport export) {
        if (export.schemaVersion() != 1) {
            throw new IllegalArgumentException("Unsupported export schema version: " + export.schemaVersion());
        }
        if (export.snapshotId().length() > 160 || export.realm().length() > 160 || export.gameBuild().length() > 40) {
            throw new IllegalArgumentException("Snapshot metadata exceeds allowed field lengths");
        }
        if (!"full".equalsIgnoreCase(export.scanType())) {
            throw new IllegalArgumentException("Only completed full scans can be imported");
        }
        Instant now = Instant.now();
        if (export.completedAt().isBefore(EARLIEST_SUPPORTED)
                || export.completedAt().isAfter(now.plus(Duration.ofMinutes(5)))) {
            throw new IllegalArgumentException("Snapshot completion time is outside the supported range");
        }
        if (export.items().size() > MAX_ITEMS) {
            throw new IllegalArgumentException("Snapshot contains too many items");
        }

        Set<String> keys = new HashSet<>();
        int buyoutPriceLevelCount = 0;
        for (SnapshotExport.SnapshotItem item : export.items()) {
            if (!keys.add(item.itemKey())) {
                throw new IllegalArgumentException("Snapshot contains duplicate item key: " + item.itemKey());
            }
            if (item.itemKey().isBlank() || item.itemKey().length() > 200
                    || item.itemId() <= 0 || item.name().isBlank() || item.name().length() > 300
                    || item.className().isBlank() || item.subclassName().isBlank()
                    || (item.iconFileId() != null && item.iconFileId() <= 0)
                    || item.unitPriceCopper() <= 0 || item.availableQuantity() < 0
                    || (item.buyoutPriceCopper() != null && item.buyoutPriceCopper() <= 0)
                    || (item.bidPriceCopper() != null && item.bidPriceCopper() <= 0)
                    || (item.buyoutPriceCopper() == null && item.bidPriceCopper() == null)) {
                throw new IllegalArgumentException("Snapshot contains an invalid item record");
            }
            long listedQuantity = 0;
            long previousPrice = 0;
            for (SnapshotExport.BuyoutPriceLevel level : item.buyoutPriceLevels()) {
                buyoutPriceLevelCount++;
                if (buyoutPriceLevelCount > MAX_BUYOUT_PRICE_LEVELS || level.unitBuyoutPriceCopper() <= previousPrice
                        || level.totalBuyoutPriceCopper() < level.unitBuyoutPriceCopper() || level.quantity() <= 0
                        || level.quantity() > item.availableQuantity() - listedQuantity) {
                    throw new IllegalArgumentException("Snapshot contains an invalid buyout price level or quantity");
                }
                previousPrice = level.unitBuyoutPriceCopper();
                listedQuantity += level.quantity();
            }
        }
        for (SnapshotExport.DailyPrice price : export.dailyPrices()) {
            if (!keys.contains(price.itemKey()) || price.day().isAfter(export.completedAt().atZone(java.time.ZoneOffset.UTC).toLocalDate())
                    || price.minPriceCopper() <= 0 || price.maxPriceCopper() < price.minPriceCopper()
                    || price.availableQuantity() < 0) {
                throw new IllegalArgumentException("Snapshot contains an invalid daily price record");
            }
        }
        Set<String> recipeKeys = new HashSet<>();
        for (SnapshotExport.CraftingProfession profession : export.professions()) {
            if (profession.professionId() <= 0 || profession.name().isBlank() || profession.name().length() > 160) {
                throw new IllegalArgumentException("Snapshot contains an invalid profession record");
            }
            for (SnapshotExport.CraftingRecipe recipe : profession.recipes()) {
                String key = profession.professionId() + ":" + recipe.recipeId();
                if (!recipeKeys.add(key) || recipe.recipeId().isBlank() || recipe.recipeId().length() > 80
                        || recipe.name().isBlank() || recipe.name().length() > 300
                        || recipe.outputItemId() <= 0 || recipe.outputQuantity() <= 0) {
                    throw new IllegalArgumentException("Snapshot contains an invalid crafting recipe");
                }
                for (SnapshotExport.CraftingReagent reagent : recipe.reagents()) {
                    if (reagent.itemId() <= 0 || reagent.quantity() <= 0) {
                        throw new IllegalArgumentException("Snapshot contains an invalid crafting reagent");
                    }
                }
                if (recipe.supported() && recipe.reagents().isEmpty()) {
                    throw new IllegalArgumentException("Supported crafting recipes must contain reagents");
                }
            }
        }
    }
}
