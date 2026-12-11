package com.example.wowflipper.crafting.application;

import com.example.wowflipper.crafting.infrastructure.BlizzardProfessionCatalogClient;
import com.example.wowflipper.shared.ApplicationException;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingContext;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeJpaRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;
import java.util.TreeSet;

@Service
@Slf4j
public class BlizzardRecipeCatalogSyncService {
    private final BlizzardProfessionCatalogClient catalog;
    private final CraftingRecipeJpaRepository recipes;
    private final BlizzardRecipeCatalogWriter writer;
    private final CraftingCatalogSyncMonitor monitor;
    private final TaskExecutor executor;

    public BlizzardRecipeCatalogSyncService(BlizzardProfessionCatalogClient catalog,
                                            CraftingRecipeJpaRepository recipes,
                                            BlizzardRecipeCatalogWriter writer,
                                            CraftingCatalogSyncMonitor monitor,
                                            @Qualifier("craftingCatalogSyncExecutor") TaskExecutor executor) {
        this.catalog = catalog;
        this.recipes = recipes;
        this.writer = writer;
        this.monitor = monitor;
        this.executor = executor;
    }

    public CraftingCatalogSyncMonitor.SyncProgress start(Collection<Integer> selectedProfessionIds) {
        if (selectedProfessionIds == null || selectedProfessionIds.isEmpty()) {
            throw new ApplicationException(ApplicationException.Code.BAD_REQUEST,
                    "Select at least one profession to synchronize");
        }
        if (selectedProfessionIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new ApplicationException(ApplicationException.Code.BAD_REQUEST,
                    "Profession selection is invalid or too large");
        }
        TreeSet<Integer> professionIds = new TreeSet<>(selectedProfessionIds);
        if (professionIds.size() > 20) {
            throw new ApplicationException(ApplicationException.Code.BAD_REQUEST,
                    "Profession selection is invalid or too large");
        }
        List<Integer> selectedProfessions = List.copyOf(professionIds);
        if (!catalog.isConfigured()) {
            throw new ApplicationException(ApplicationException.Code.SERVICE_UNAVAILABLE,
                    "Set WOWFLIPPER_BNET_CLIENT_ID and WOWFLIPPER_BNET_CLIENT_SECRET to load Blizzard recipes");
        }
        if (!monitor.start()) {
            throw new ApplicationException(ApplicationException.Code.CONFLICT,
                    "A profession catalog synchronization is already running");
        }
        try {
            executor.execute(() -> synchronize(selectedProfessions));
        } catch (RuntimeException exception) {
            monitor.fail("Could not start profession catalog synchronization");
            throw exception;
        }
        return monitor.current();
    }

    public CraftingCatalogSyncMonitor.SyncProgress status() {
        return monitor.current();
    }

    private void synchronize(Collection<Integer> professionIds) {
        try {
            CraftingContext context = recipes.findLatestContext();
            if (context == null) {
                throw new IllegalStateException("Synchronize a market snapshot before loading profession recipes");
            }
            monitor.update("Discovering selected Blizzard profession recipes", 0, 0, 0);
            BlizzardProfessionCatalogClient.CatalogResult result = catalog.fetchRecipes(professionIds,
                    (processed, total) -> monitor.update("Loading Blizzard recipe details", processed, total, 0));
            if (result.discoveredRecipes() == 0) {
                throw new IllegalStateException("Blizzard returned no recipes for the selected professions; existing add-on data was kept");
            }
            monitor.update("Saving Blizzard recipes", result.discoveredRecipes(), result.discoveredRecipes(), 0);
            int stored = writer.replace(context, professionIds, result.recipes());
            monitor.complete(result.discoveredRecipes(), stored);
            log.info("Blizzard crafting catalog sync completed: professions={} discovered={} stored={}",
                    professionIds.size(), result.discoveredRecipes(), stored);
        } catch (RuntimeException exception) {
            String message = exception.getMessage() == null ? "Unknown API error" : exception.getMessage();
            log.warn("Blizzard crafting catalog sync failed: type={} message={}",
                    exception.getClass().getSimpleName(), message);
            monitor.fail("Blizzard recipe sync failed: " + message);
        }
    }
}
