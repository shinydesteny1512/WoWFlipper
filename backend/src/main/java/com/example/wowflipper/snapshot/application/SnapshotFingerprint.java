package com.example.wowflipper.snapshot.application;

import com.example.wowflipper.snapshot.domain.SnapshotExport;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.stereotype.Component;

@Component
public class SnapshotFingerprint {
    public String sha256(SnapshotExport export) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (var data = new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), digest))) {
                data.writeInt(export.schemaVersion());
                data.writeUTF(export.snapshotId());
                data.writeUTF(export.realm());
                data.writeUTF(export.gameBuild());
                data.writeLong(export.completedAt().getEpochSecond());
                data.writeInt(export.completedAt().getNano());
                data.writeUTF(export.scanType());
                var items = export.items().stream().sorted(java.util.Comparator.comparing(SnapshotExport.SnapshotItem::itemKey)).toList();
                data.writeInt(items.size());
                for (SnapshotExport.SnapshotItem item : items) {
                    data.writeUTF(item.itemKey());
                    data.writeInt(item.itemId());
                    data.writeUTF(item.name());
                    data.writeInt(item.classId());
                    data.writeUTF(item.className());
                    data.writeInt(item.subclassId());
                    data.writeUTF(item.subclassName());
                    data.writeBoolean(item.quality() != null);
                    if (item.quality() != null) data.writeInt(item.quality());
                    data.writeLong(item.unitPriceCopper());
                    data.writeLong(item.availableQuantity());
                    if (item.iconFileId() != null) {
                        data.writeUTF("iconFileId");
                        data.writeLong(item.iconFileId());
                    }
                    if ((item.buyoutPriceCopper() != null && item.buyoutPriceCopper() != item.unitPriceCopper())
                            || item.bidPriceCopper() != null) {
                        data.writeUTF("auctionPrices");
                        data.writeLong(item.buyoutPriceCopper() == null ? 0 : item.buyoutPriceCopper());
                        data.writeLong(item.bidPriceCopper() == null ? 0 : item.bidPriceCopper());
                    }
                    if (!item.buyoutPriceLevels().isEmpty()) {
                        data.writeUTF("buyoutPriceLevels");
                        var priceLevels = item.buyoutPriceLevels().stream()
                                .sorted(java.util.Comparator.comparingLong(SnapshotExport.BuyoutPriceLevel::unitBuyoutPriceCopper))
                                .toList();
                        data.writeInt(priceLevels.size());
                        for (SnapshotExport.BuyoutPriceLevel level : priceLevels) {
                            data.writeLong(level.unitBuyoutPriceCopper());
                            data.writeLong(level.totalBuyoutPriceCopper());
                            data.writeLong(level.quantity());
                        }
                    }
                }
                var prices = export.dailyPrices().stream()
                        .sorted(java.util.Comparator.comparing(SnapshotExport.DailyPrice::itemKey)
                                .thenComparing(SnapshotExport.DailyPrice::day)).toList();
                data.writeInt(prices.size());
                for (SnapshotExport.DailyPrice price : prices) {
                    data.writeUTF(price.itemKey());
                    data.writeUTF(price.day().toString());
                    data.writeLong(price.minPriceCopper());
                    data.writeLong(price.maxPriceCopper());
                    data.writeLong(price.availableQuantity());
                }
                var professions = export.professions().stream()
                        .sorted(java.util.Comparator.comparingInt(SnapshotExport.CraftingProfession::professionId)).toList();
                data.writeInt(professions.size());
                for (SnapshotExport.CraftingProfession profession : professions) {
                    data.writeInt(profession.professionId());
                    data.writeUTF(profession.name());
                    var recipes = profession.recipes().stream()
                            .sorted(java.util.Comparator.comparing(SnapshotExport.CraftingRecipe::recipeId)).toList();
                    data.writeInt(recipes.size());
                    for (SnapshotExport.CraftingRecipe recipe : recipes) {
                        data.writeUTF(recipe.recipeId());
                        data.writeUTF(recipe.name());
                        data.writeInt(recipe.outputItemId());
                        data.writeInt(recipe.outputQuantity());
                        data.writeBoolean(recipe.supported());
                        var reagents = recipe.reagents().stream()
                                .sorted(java.util.Comparator.comparingInt(SnapshotExport.CraftingReagent::itemId)).toList();
                        data.writeInt(reagents.size());
                        for (SnapshotExport.CraftingReagent reagent : reagents) {
                            data.writeInt(reagent.itemId());
                            data.writeInt(reagent.quantity());
                        }
                    }
                }
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException | IOException exception) {
            throw new IllegalStateException("Could not fingerprint snapshot", exception);
        }
    }
}
