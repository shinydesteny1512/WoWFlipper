package com.example.wowflipper.crafting.application;

import com.example.wowflipper.crafting.infrastructure.BlizzardProfessionCatalogClient;
import com.example.wowflipper.shared.ApplicationException;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingContext;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeJpaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.core.task.TaskExecutor;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

class BlizzardRecipeCatalogSyncServiceTests {
    @Test
    void synchronizesSelectedProfessionCatalogAsBackgroundWork() {
        // given
        BlizzardProfessionCatalogClient catalog = mock(BlizzardProfessionCatalogClient.class);
        when(catalog.isConfigured()).thenReturn(true);
        var recipe = new BlizzardProfessionCatalogClient.ApiRecipe(
                164, "Blacksmithing", "42", "Steel Sword", 123, 1, true, List.of());
        when(catalog.fetchRecipes(eq(List.of(164)), any()))
                .thenReturn(new BlizzardProfessionCatalogClient.CatalogResult(1, 1, List.of(recipe)));
        CraftingRecipeJpaRepository recipes = mock(CraftingRecipeJpaRepository.class);
        CraftingContext context = mock(CraftingContext.class);
        when(recipes.findLatestContext()).thenReturn(context);
        BlizzardRecipeCatalogWriter writer = mock(BlizzardRecipeCatalogWriter.class);
        when(writer.replace(context, List.of(164), List.of(recipe))).thenReturn(1);
        CraftingCatalogSyncMonitor monitor = new CraftingCatalogSyncMonitor();
        TaskExecutor executor = Runnable::run;
        BlizzardRecipeCatalogSyncService service = new BlizzardRecipeCatalogSyncService(
                catalog, recipes, writer, monitor, executor);

        // when
        var status = service.start(List.of(164));

        // then
        assertThat(status.state()).isEqualTo("completed");
        assertThat(status.recipesStored()).isEqualTo(1);
        verify(writer).replace(context, List.of(164), List.of(recipe));
    }

    @Test
    void rejectsSyncWithoutCredentials() {
        // given
        BlizzardProfessionCatalogClient catalog = mock(BlizzardProfessionCatalogClient.class);
        when(catalog.isConfigured()).thenReturn(false);
        var service = service(catalog, new CraftingCatalogSyncMonitor(), Runnable::run);

        // when / then
        assertThatThrownBy(() -> service.start(List.of(164)))
                .isInstanceOf(ApplicationException.class)
                .extracting(exception -> ((ApplicationException) exception).getCode())
                .isEqualTo(ApplicationException.Code.SERVICE_UNAVAILABLE);
    }

    @Test
    void rejectsConcurrentCatalogSync() {
        // given
        BlizzardProfessionCatalogClient catalog = mock(BlizzardProfessionCatalogClient.class);
        when(catalog.isConfigured()).thenReturn(true);
        AtomicReference<Runnable> queuedTask = new AtomicReference<>();
        CraftingCatalogSyncMonitor monitor = new CraftingCatalogSyncMonitor();
        var service = service(catalog, monitor, queuedTask::set);
        service.start(List.of(164));

        // when / then
        assertThatThrownBy(() -> service.start(List.of(171)))
                .isInstanceOf(ApplicationException.class)
                .extracting(exception -> ((ApplicationException) exception).getCode())
                .isEqualTo(ApplicationException.Code.CONFLICT);
        assertThat(queuedTask.get()).isNotNull();
    }

    @Test
    void keepsExistingCatalogWhenNoMarketSnapshotExists() {
        // given
        BlizzardProfessionCatalogClient catalog = mock(BlizzardProfessionCatalogClient.class);
        when(catalog.isConfigured()).thenReturn(true);
        CraftingRecipeJpaRepository recipes = mock(CraftingRecipeJpaRepository.class);
        when(recipes.findLatestContext()).thenReturn(null);
        BlizzardRecipeCatalogWriter writer = mock(BlizzardRecipeCatalogWriter.class);
        CraftingCatalogSyncMonitor monitor = new CraftingCatalogSyncMonitor();
        var service = new BlizzardRecipeCatalogSyncService(catalog, recipes, writer, monitor, Runnable::run);

        // when
        var status = service.start(List.of(164));

        // then
        assertThat(status.state()).isEqualTo("failed");
        assertThat(status.message()).contains("Synchronize a market snapshot");
        verify(writer, never()).replace(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.anyCollection(), org.mockito.ArgumentMatchers.anyList());
    }

    private BlizzardRecipeCatalogSyncService service(BlizzardProfessionCatalogClient catalog,
                                                      CraftingCatalogSyncMonitor monitor,
                                                      TaskExecutor executor) {
        return new BlizzardRecipeCatalogSyncService(catalog, mock(CraftingRecipeJpaRepository.class),
                mock(BlizzardRecipeCatalogWriter.class), monitor, executor);
    }
}
