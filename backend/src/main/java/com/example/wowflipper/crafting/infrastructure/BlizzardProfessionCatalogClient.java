package com.example.wowflipper.crafting.infrastructure;

import com.example.wowflipper.shared.CraftingReagent;
import com.example.wowflipper.shared.BattleNetGameDataClient;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.BiConsumer;

@Component
@Slf4j
@RequiredArgsConstructor
public class BlizzardProfessionCatalogClient {
    private static final int RECIPE_REQUEST_CONCURRENCY = 6;
    private final BattleNetGameDataClient gameData;
    private final Cache<Integer, Optional<RecipeDocument>> recipeCache = Caffeine.newBuilder()
            .maximumSize(20_000)
            .expireAfterWrite(Duration.ofDays(30))
            .build();
    private volatile List<ProfessionSummary> cachedProfessions;
    private volatile long professionsCachedAtMillis;

    public boolean isConfigured() {
        return gameData.isConfigured();
    }

    public List<ProfessionSummary> professions() {
        if (!isConfigured()) return List.of();
        long now = System.currentTimeMillis();
        List<ProfessionSummary> cached = cachedProfessions;
        if (cached != null && now - professionsCachedAtMillis < Duration.ofHours(12).toMillis()) return cached;
        try {
            ProfessionIndex index = gameData.get("profession/index", ProfessionIndex.class);
            List<ProfessionSummary> professions = index == null || index.professions() == null ? List.of()
                    : index.professions().stream()
                    .filter(profession -> profession.id() > 0 && profession.name() != null && !profession.name().isBlank())
                    .map(profession -> new ProfessionSummary(profession.id(), profession.name()))
                    .sorted(Comparator.comparing(ProfessionSummary::name, String.CASE_INSENSITIVE_ORDER))
                    .toList();
            cachedProfessions = professions;
            professionsCachedAtMillis = now;
            return professions;
        } catch (RuntimeException exception) {
            log.warn("Battle.net profession index unavailable; keeping add-on recipe catalog: {}", exception.getMessage());
            return cached == null ? List.of() : cached;
        }
    }

    public CatalogResult fetchRecipes(Collection<Integer> selectedProfessionIds, BiConsumer<Integer, Integer> progress) {
        if (!isConfigured()) throw new IllegalStateException("Battle.net credentials are required to synchronize profession recipes");
        Map<Integer, ProfessionSummary> professionNames = new LinkedHashMap<>();
        professions().forEach(profession -> professionNames.put(profession.id(), profession));

        List<RecipeReference> references = new ArrayList<>();
        for (Integer professionId : selectedProfessionIds) {
            ProfessionSummary summary = professionNames.get(professionId);
            if (summary == null) continue;
            ProfessionDocument profession = gameData.get("profession/" + professionId, ProfessionDocument.class);
            if (profession == null || profession.skillTiers() == null) continue;
            for (SkillTierReference tier : profession.skillTiers()) {
                SkillTierDocument tierDocument = gameData.get(
                        "profession/" + professionId + "/skill-tier/" + tier.id(), SkillTierDocument.class);
                if (tierDocument == null || tierDocument.categories() == null) continue;
                for (RecipeCategory category : tierDocument.categories()) {
                    if (category.recipes() == null) continue;
                    for (RecipeSummary recipe : category.recipes()) {
                        if (recipe.id() > 0) references.add(new RecipeReference(recipe.id(), recipe.name(),
                                professionId, summary.name()));
                    }
                }
            }
        }

        Map<Integer, RecipeReference> uniqueReferences = new LinkedHashMap<>();
        references.forEach(reference -> uniqueReferences.putIfAbsent(reference.id(), reference));
        List<RecipeReference> unique = List.copyOf(uniqueReferences.values());
        List<ApiRecipe> recipes = new ArrayList<>();
        int completed = 0;
        progress.accept(completed, unique.size());
        try (ExecutorService executor = Executors.newFixedThreadPool(RECIPE_REQUEST_CONCURRENCY)) {
            List<CompletableFuture<Optional<ApiRecipe>>> futures = unique.stream()
                    .map(reference -> CompletableFuture.supplyAsync(() -> fetchRecipe(reference), executor))
                    .toList();
            for (CompletableFuture<Optional<ApiRecipe>> future : futures) {
                Optional<ApiRecipe> recipe;
                try {
                    recipe = future.join();
                } catch (CompletionException exception) {
                    throw exception.getCause() instanceof RuntimeException runtimeException
                            ? runtimeException : exception;
                }
                recipe.ifPresent(recipes::add);
                progress.accept(++completed, unique.size());
            }
        }
        return new CatalogResult(unique.size(), recipes.size(), List.copyOf(recipes));
    }

    private Optional<ApiRecipe> fetchRecipe(RecipeReference reference) {
        Optional<RecipeDocument> document = recipeCache.get(reference.id(), id -> {
            try {
                return Optional.ofNullable(gameData.get("recipe/" + id, RecipeDocument.class));
            } catch (RestClientResponseException exception) {
                if (exception.getStatusCode().value() == 404) return Optional.empty();
                throw exception;
            }
        });
        if (document.isEmpty()) return Optional.empty();
        RecipeDocument recipe = document.get();
        if (recipe.craftedItem() == null || recipe.craftedItem().id() <= 0
                || recipe.craftedQuantity() == null || recipe.craftedQuantity().value() <= 0) {
            return Optional.empty();
        }
        List<CraftingReagent> reagents = recipe.reagents() == null ? List.of()
                : recipe.reagents().stream()
                .filter(reagent -> reagent.reagent() != null && reagent.reagent().id() > 0 && reagent.quantity() > 0)
                .map(reagent -> new CraftingReagent(reagent.reagent().id(), reagent.quantity()))
                .toList();
        boolean supported = recipe.reagents() != null && !recipe.reagents().isEmpty()
                && reagents.size() == recipe.reagents().size();
        String recipeName = preferred(recipe.name(), reference.name());
        return Optional.of(new ApiRecipe(reference.professionId(), reference.professionName(),
                Integer.toString(reference.id()), recipeName, recipe.craftedItem().id(),
                recipe.craftedQuantity().value(), supported, reagents));
    }

    private String preferred(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value;
    }

    public record ProfessionSummary(int id, String name) { }

    public record ApiRecipe(int professionId, String professionName, String recipeId, String recipeName,
                            int outputItemId, int outputQuantity, boolean supported, List<CraftingReagent> reagents) {
        public ApiRecipe {
            reagents = List.copyOf(reagents);
        }
    }

    public record CatalogResult(int discoveredRecipes, int loadedRecipes, List<ApiRecipe> recipes) {
        public CatalogResult {
            recipes = List.copyOf(recipes);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ProfessionIndex(List<ProfessionReference> professions) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ProfessionReference(int id, String name) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ProfessionDocument(int id, String name,
                                     @JsonProperty("skill_tiers") List<SkillTierReference> skillTiers) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SkillTierReference(int id, String name) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SkillTierDocument(int id, String name, List<RecipeCategory> categories) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RecipeCategory(String name, List<RecipeSummary> recipes) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RecipeSummary(int id, String name) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RecipeReference(int id, String name, int professionId, String professionName) {
        private RecipeReference(int id, String name) {
            this(id, name, 0, "");
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RecipeDocument(int id, String name,
                                  @JsonProperty("crafted_item") CraftedItem craftedItem,
                                  @JsonProperty("crafted_quantity") CraftedQuantity craftedQuantity,
                                  List<RecipeReagent> reagents) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CraftedItem(int id, String name) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record CraftedQuantity(int value) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RecipeReagent(ReagentItem reagent, int quantity) { }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ReagentItem(int id, String name) { }
}
