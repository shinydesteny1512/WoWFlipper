package com.example.wowflipper.crafting.application;

import com.example.wowflipper.crafting.infrastructure.BlizzardProfessionCatalogClient.ApiRecipe;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;

@Service
@RequiredArgsConstructor
public class BlizzardRecipeCatalogWriter {
    private final CraftingRecipeJpaRepository recipes;

    @Transactional
    public int replace(CraftingContext context, Collection<Integer> professionIds, List<ApiRecipe> catalog) {
        recipes.deleteByRealmAndBuildAndSourceAndProfessions(context.getRealmKey(), context.getGameBuild(),
                "BLIZZARD_API", professionIds);
        List<CraftingRecipeEntity> entities = catalog.stream()
                .map(recipe -> new CraftingRecipeEntity(context.getRealmKey(), context.getGameBuild(),
                        recipe.professionId(), recipe.professionName(), recipe.recipeId(), recipe.recipeName(),
                        recipe.outputItemId(), recipe.outputQuantity(), recipe.supported(), recipe.reagents(),
                        "BLIZZARD_API"))
                .toList();
        recipes.saveAll(entities);
        return entities.size();
    }
}
