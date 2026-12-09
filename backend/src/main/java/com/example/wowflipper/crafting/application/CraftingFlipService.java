package com.example.wowflipper.crafting.application;

import com.example.wowflipper.crafting.infrastructure.CraftingMarketRepository;
import com.example.wowflipper.crafting.infrastructure.CraftingMarketRow;
import com.example.wowflipper.shared.CraftingReagent;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingContext;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.DailyPriceHistoryJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.PriceBaselineProjection;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

@Service
public class CraftingFlipService {
    private final CraftingRecipeJpaRepository recipes;
    private final CraftingMarketRepository market;
    private final DailyPriceHistoryJpaRepository history;
    private final double auctionHouseCut;
    private final double minimumRoi;

    public CraftingFlipService(CraftingRecipeJpaRepository recipes, CraftingMarketRepository market,
                               DailyPriceHistoryJpaRepository history,
                               @Value("${wowflipper.market.auction-house-cut:0.05}") double auctionHouseCut,
                               @Value("${wowflipper.market.minimum-roi:0.10}") double minimumRoi) {
        this.recipes = recipes;
        this.market = market;
        this.history = history;
        this.auctionHouseCut = auctionHouseCut;
        this.minimumRoi = minimumRoi;
    }

    public List<Profession> professions() {
        return recipes.findLatestProfessions().stream()
                .map(row -> new Profession(row.getProfessionId(), row.getProfessionName())).toList();
    }

    public CraftingPage flips(Collection<Integer> selected, int page, int size) {
        if (page < 0 || !List.of(25, 50, 100).contains(size)) {
            throw new IllegalArgumentException("Page must be non-negative and size must be 25, 50, or 100");
        }
        CraftingContext context = recipes.findLatestContext();
        if (context == null || selected == null || selected.isEmpty()) return new CraftingPage(List.of(), page, size, 0, selected == null ? List.of() : List.copyOf(selected));
        List<CraftingRecipeEntity> selectedRecipes = recipes.findForProfessions(context.getRealmKey(), context.getGameBuild(), selected);
        List<Integer> itemIds = new ArrayList<>();
        selectedRecipes.stream().filter(CraftingRecipeEntity::isSupported).forEach(recipe -> {
            itemIds.add(recipe.getOutputItemId());
            recipe.getReagents().forEach(reagent -> itemIds.add(reagent.itemId()));
        });
        if (itemIds.isEmpty()) return new CraftingPage(List.of(), page, size, 0, List.copyOf(selected));

        Map<Integer, List<CraftingMarketRow>> marketByItem = new HashMap<>();
        market.findLatestItemsByItemIds(new LinkedHashSet<>(itemIds))
                .forEach(row -> marketByItem.computeIfAbsent(row.getItemId(), ignored -> new ArrayList<>()).add(row));
        Collection<String> outputKeys = selectedRecipes.stream().filter(CraftingRecipeEntity::isSupported)
                .flatMap(recipe -> marketByItem.getOrDefault(recipe.getOutputItemId(), List.of()).stream())
                .map(CraftingMarketRow::getItemKey).distinct().toList();
        Map<String, PriceBaselineProjection> baselines = new HashMap<>();
        if (!outputKeys.isEmpty()) {
            history.findLatestMedianPriceBaselines(outputKeys, LocalDate.now().minusDays(7), LocalDate.now())
                    .forEach(row -> baselines.put(row.getItemKey(), row));
        }

        List<CraftingOpportunity> opportunities = new ArrayList<>();
        for (CraftingRecipeEntity recipe : selectedRecipes) {
            if (!recipe.isSupported() || recipe.getReagents().isEmpty()) continue;
            long materialCost = 0;
            List<MaterialCost> materials = new ArrayList<>();
            boolean complete = true;
            for (CraftingReagent reagent : recipe.getReagents()) {
                CraftingMarketRow cheapest = marketByItem.getOrDefault(reagent.itemId(), List.of()).stream()
                        .filter(row -> row.getBuyoutPriceCopper() != null
                                && row.getAvailableQuantity() >= reagent.quantity())
                        .min(Comparator.comparing(CraftingMarketRow::getBuyoutPriceCopper)).orElse(null);
                if (cheapest == null) { complete = false; break; }
                long cost = Math.multiplyExact(cheapest.getBuyoutPriceCopper(), reagent.quantity());
                materialCost = Math.addExact(materialCost, cost);
                materials.add(new MaterialCost(reagent.itemId(), cheapest.getItemName(), reagent.quantity(),
                        cheapest.getBuyoutPriceCopper(), cost));
            }
            if (!complete || materialCost <= 0) continue;
            List<CraftingMarketRow> outputItems = marketByItem.getOrDefault(recipe.getOutputItemId(), List.of());
            if (outputItems.size() != 1) continue;
            for (CraftingMarketRow output : outputItems) {
                PriceBaselineProjection baseline = baselines.get(output.getItemKey());
                if (baseline == null || baseline.getHistoryDays() < 3) continue;
                long salePrice = baseline.getMedianPriceCopper().longValue();
                long netRevenue = BigDecimal.valueOf(salePrice).multiply(BigDecimal.valueOf(recipe.getOutputQuantity()))
                        .multiply(BigDecimal.valueOf(1 - auctionHouseCut)).longValue();
                long profit = netRevenue - materialCost;
                double roi = (double) profit / materialCost;
                if (profit <= 0 || roi < minimumRoi) continue;
                opportunities.add(new CraftingOpportunity(recipe.getProfessionId(), recipe.getProfessionName(),
                        recipe.getRecipeKey(), recipe.getRecipeName(), output.getItemKey(), output.getItemId(),
                        output.getItemName(), recipe.getOutputQuantity(), materialCost, salePrice, netRevenue,
                        profit, roi, baseline.getHistoryDays(), List.copyOf(materials)));
            }
        }
        opportunities.sort(Comparator.comparingLong(CraftingOpportunity::expectedProfitCopper).reversed());
        int from = (int) Math.min((long) page * size, opportunities.size());
        int to = Math.min(from + size, opportunities.size());
        return new CraftingPage(opportunities.subList(from, to), page, size, opportunities.size(), List.copyOf(selected));
    }

    public record Profession(int id, String name) { }
    public record MaterialCost(int itemId, String name, int quantity, long unitBuyoutCopper, long totalCostCopper) { }
    public record CraftingOpportunity(int professionId, String professionName, String recipeId, String recipeName,
                                      String outputItemKey, int outputItemId, String outputName, int outputQuantity,
                                      long materialCostCopper, long referencePriceCopper, long netRevenueCopper,
                                      long expectedProfitCopper, double roi, long historyDays,
                                      List<MaterialCost> materials) { }
    public record CraftingPage(List<CraftingOpportunity> items, int page, int size, long total,
                               List<Integer> selectedProfessions) { }
}
