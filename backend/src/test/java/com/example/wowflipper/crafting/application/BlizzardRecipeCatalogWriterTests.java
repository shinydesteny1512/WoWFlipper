package com.example.wowflipper.crafting.application;

import com.example.wowflipper.crafting.infrastructure.BlizzardProfessionCatalogClient;
import com.example.wowflipper.shared.CraftingReagent;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingContext;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeJpaRepository;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class BlizzardRecipeCatalogWriterTests {
    @Test
    void replacesOnlyTheSelectedBlizzardProfessionRecipes() {
        // given
        CraftingRecipeJpaRepository recipes = mock(CraftingRecipeJpaRepository.class);
        CraftingContext context = mock(CraftingContext.class);
        when(context.getRealmKey()).thenReturn("Realm");
        when(context.getGameBuild()).thenReturn("16001");
        var catalogRecipe = new BlizzardProfessionCatalogClient.ApiRecipe(164, "Blacksmithing",
                "42", "Steel Sword", 123, 2, true, List.of(new CraftingReagent(456, 5)));
        var writer = new BlizzardRecipeCatalogWriter(recipes);

        // when
        int stored = writer.replace(context, List.of(164), List.of(catalogRecipe));

        // then
        assertThat(stored).isEqualTo(1);
        verify(recipes).deleteByRealmAndBuildAndSourceAndProfessions("Realm", "16001", "BLIZZARD_API", List.of(164));
        ArgumentCaptor<List<CraftingRecipeEntity>> entities = ArgumentCaptor.forClass(List.class);
        verify(recipes).saveAll(entities.capture());
        assertThat(entities.getValue()).singleElement().satisfies(entity -> {
            assertThat(entity.getSource()).isEqualTo("BLIZZARD_API");
            assertThat(entity.getRecipeKey()).isEqualTo("42");
            assertThat(entity.isSupported()).isTrue();
            assertThat(entity.getReagents()).containsExactly(new CraftingReagent(456, 5));
        });
    }
}
