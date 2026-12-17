package com.example.wowflipper.snapshot.application;

import com.example.wowflipper.snapshot.domain.SnapshotExport;
import com.example.wowflipper.snapshot.domain.SnapshotExport.DailyPrice;
import com.example.wowflipper.shared.ApplicationException;
import com.example.wowflipper.snapshot.infrastructure.persistence.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
@Slf4j
@RequiredArgsConstructor
public class SnapshotImportWriter {
    private static final int ITEM_BATCH_SIZE = 500;
    private static final int HISTORY_BATCH_SIZE = 1_000;
    private static final int HISTORY_LOG_INTERVAL = 10_000;
    private final GameRealmJpaRepository realms;
    private final MarketSnapshotJpaRepository snapshots;
    private final SnapshotItemJpaRepository items;
    private final SnapshotBuyoutPriceLevelBatchOperations buyoutPriceLevels;
    private final DailyPriceHistoryJpaRepository history;
    private final CraftingRecipeJpaRepository craftingRecipes;

    @Transactional
    public ImportResult save(SnapshotExport export, String payloadSha256, SnapshotSyncMonitor monitor) {
        return save(export, payloadSha256, List.of(), monitor);
    }

    @Transactional
    public ImportResult save(SnapshotExport export, String payloadSha256,
                             List<DailyPrice> excludedHistoryPoints, SnapshotSyncMonitor monitor) {
        Optional<MarketSnapshotEntity> existing = snapshots.findById(export.snapshotId());
        if (existing.isPresent()) {
            if (!existing.get().getPayloadSha256().equals(payloadSha256)) {
                throw new ApplicationException(ApplicationException.Code.CONFLICT,
                        "Snapshot ID already exists with different content");
            }
            history.deleteBatch(existing.get().getRealm().getId(), excludedHistoryPoints);
            items.applyPriceAnomalies(export.snapshotId(), export.items());
            persistCraftingRecipes(export);
            return new ImportResult(false, export.items().size());
        }

        GameRealmEntity realm = realms.findByRealmKeyAndGameBuild(export.realm(), export.gameBuild())
                .orElseGet(() -> realms.save(new GameRealmEntity(export.realm(), export.gameBuild())));
        history.deleteBatch(realm.getId(), excludedHistoryPoints);
        snapshots.saveAndFlush(new MarketSnapshotEntity(export.snapshotId(), realm,
                export.completedAt(), export.scanType(), export.schemaVersion(), export.items().size(),
                payloadSha256, Instant.now()));
        persistCraftingRecipes(export);

        int totalItems = export.items().size();
        long itemWriteStartedAt = System.nanoTime();
        log.info("Snapshot sync item insert started: rows={} batchSize={}", totalItems, ITEM_BATCH_SIZE);
        for (int batchStart = 0; batchStart < totalItems; batchStart += ITEM_BATCH_SIZE) {
            int batchSize = Math.min(ITEM_BATCH_SIZE, totalItems - batchStart);
            List<SnapshotExport.SnapshotItem> itemBatch = export.items().subList(batchStart, batchStart + batchSize);
            items.insertBatch(export.snapshotId(), itemBatch);
            buyoutPriceLevels.insertBatch(export.snapshotId(), itemBatch);

            int processed = batchStart + batchSize;
            int percent = 65 + (int) Math.floor((processed * 20.0) / totalItems);
            monitor.update("database-items", "Saving items: " + processed + " / " + totalItems,
                    percent, processed, totalItems);
            if (processed == totalItems || processed % 5_000 == 0) {
                log.info("Snapshot sync stored items: {}/{} elapsedMs={}", processed, totalItems,
                        (System.nanoTime() - itemWriteStartedAt) / 1_000_000);
            }
        }
        log.info("Snapshot sync item insert completed: rows={} elapsedMs={}", totalItems,
                (System.nanoTime() - itemWriteStartedAt) / 1_000_000);

        int totalPrices = export.dailyPrices().size();
        upsertDailyPrices(realm.getId(), export.dailyPrices(), monitor);
        monitor.update("database-commit", "Committing PostgreSQL transaction", 99,
                totalPrices, totalPrices);
        log.info("Snapshot sync database work complete; committing transaction");
        return new ImportResult(true, export.items().size());
    }

    private void persistCraftingRecipes(SnapshotExport export) {
        if (export.professions().isEmpty()) return;
        craftingRecipes.deleteByRealmAndBuildAndSource(export.realm(), export.gameBuild(), "ADDON");
        List<CraftingRecipeEntity> recipes = export.professions().stream()
                .flatMap(profession -> profession.recipes().stream().map(recipe -> new CraftingRecipeEntity(
                        export.realm(), export.gameBuild(), profession.professionId(), profession.name(),
                        recipe.recipeId(), recipe.name(), recipe.outputItemId(), recipe.outputQuantity(),
                        recipe.supported(), recipe.reagents().stream()
                                .map(reagent -> new com.example.wowflipper.shared.CraftingReagent(
                                        reagent.itemId(), reagent.quantity())).toList())))
                .toList();
        craftingRecipes.saveAll(recipes);
    }

    private void upsertDailyPrices(Long realmId, List<DailyPrice> prices, SnapshotSyncMonitor monitor) {
        int total = prices.size();
        long startedAt = System.nanoTime();
        log.info("Snapshot sync history upsert started: rows={} batchSize={}", total, HISTORY_BATCH_SIZE);

        for (int batchStart = 0; batchStart < total; batchStart += HISTORY_BATCH_SIZE) {
            int batchSize = Math.min(HISTORY_BATCH_SIZE, total - batchStart);
            history.upsertBatch(realmId, prices.subList(batchStart, batchStart + batchSize));

            int processed = batchStart + batchSize;
            int percent = 85 + (int) Math.floor((processed * 14.0) / total);
            monitor.update("database-history", "Saving price history: " + processed + " / " + total,
                    percent, processed, total);
            if (processed % HISTORY_LOG_INTERVAL == 0 || processed == total) {
                log.info("Snapshot sync history upsert progress: {}/{} rows", processed, total);
            }
        }

        log.info("Snapshot sync history upsert completed: rows={} elapsedMs={}", total,
                (System.nanoTime() - startedAt) / 1_000_000);
    }

    public record ImportResult(boolean imported, int itemCount) {
    }
}
