package com.example.wowflipper.crafting.application;

import com.example.wowflipper.crafting.infrastructure.CraftingMarketRepository;
import com.example.wowflipper.crafting.infrastructure.CraftingMarketRow;
import com.example.wowflipper.crafting.infrastructure.BlizzardProfessionCatalogClient;
import com.example.wowflipper.shared.CraftingReagent;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingContext;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.DailyPriceHistoryJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.PriceBaselineProjection;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class CraftingFlipService {
    private final CraftingRecipeJpaRepository recipes;
    private final CraftingMarketRepository market;
    private final DailyPriceHistoryJpaRepository history;
    private final BlizzardProfessionCatalogClient blizzardCatalog;
    private final double auctionHouseCut;
    private final double minimumRoi;
    private final Duration staleAfter;

    @Autowired
    public CraftingFlipService(CraftingRecipeJpaRepository recipes, CraftingMarketRepository market,
                               DailyPriceHistoryJpaRepository history,
                               @Value("${wowflipper.market.auction-house-cut:0.05}") double auctionHouseCut,
                               @Value("${wowflipper.market.minimum-roi:0.10}") double minimumRoi,
                               BlizzardProfessionCatalogClient blizzardCatalog,
                               @Value("${wowflipper.market.stale-after:PT24H}") Duration staleAfter) {
        this.recipes = recipes;
        this.market = market;
        this.history = history;
        this.blizzardCatalog = blizzardCatalog;
        this.staleAfter = staleAfter;
        this.auctionHouseCut = auctionHouseCut;
        this.minimumRoi = minimumRoi;
    }

    CraftingFlipService(CraftingRecipeJpaRepository recipes, CraftingMarketRepository market,
                        DailyPriceHistoryJpaRepository history, double auctionHouseCut, double minimumRoi) {
        this(recipes, market, history, auctionHouseCut, minimumRoi, null, Duration.ofHours(24));
    }

    CraftingFlipService(CraftingRecipeJpaRepository recipes, CraftingMarketRepository market,
                        DailyPriceHistoryJpaRepository history, double auctionHouseCut, double minimumRoi,
                        BlizzardProfessionCatalogClient blizzardCatalog) {
        this(recipes, market, history, auctionHouseCut, minimumRoi, blizzardCatalog, Duration.ofHours(24));
    }

    public List<Profession> professions() {
        Map<Integer, Profession> available = new LinkedHashMap<>();
        if (blizzardCatalog != null) {
            blizzardCatalog.professions().forEach(profession ->
                    available.put(profession.id(), new Profession(profession.id(), profession.name())));
        }
        recipes.findLatestProfessions().forEach(row -> available.putIfAbsent(row.getProfessionId(),
                new Profession(row.getProfessionId(), row.getProfessionName())));
        return available.values().stream().sorted(Comparator.comparing(Profession::name,
                String.CASE_INSENSITIVE_ORDER)).toList();
    }

    public CraftingPage flips(Collection<Integer> selected, int page, int size) {
        if (page < 0 || !List.of(25, 50, 100).contains(size)) {
            throw new IllegalArgumentException("Page must be non-negative and size must be 25, 50, or 100");
        }
        CraftingContext context = recipes.findLatestContext();
        if (context == null) return emptyPage(page, size, selected);
        if (selected == null || selected.isEmpty()) {
            return emptyPage(page, size, selected, context.getCompletedAt());
        }
        List<CraftingRecipeEntity> selectedRecipes = mergeSupportedRecipes(
                recipes.findForProfessions(context.getRealmKey(), context.getGameBuild(), selected));
        List<Integer> itemIds = new ArrayList<>();
        selectedRecipes.stream().filter(CraftingRecipeEntity::isSupported).forEach(recipe -> {
            itemIds.add(recipe.getOutputItemId());
            recipe.getReagents().forEach(reagent -> itemIds.add(reagent.itemId()));
        });
        if (itemIds.isEmpty()) return emptyPage(page, size, selected, context.getCompletedAt());

        Map<Integer, List<CraftingMarketRow>> marketByItem = new HashMap<>();
        market.findLatestItemsByItemIds(new LinkedHashSet<>(itemIds))
                .forEach(row -> marketByItem.computeIfAbsent(row.getItemId(), ignored -> new ArrayList<>()).add(row));
        Collection<String> outputKeys = selectedRecipes.stream().filter(CraftingRecipeEntity::isSupported)
                .flatMap(recipe -> marketByItem.getOrDefault(recipe.getOutputItemId(), List.of()).stream())
                .map(CraftingMarketRow::getItemKey).distinct().toList();
        Map<String, PriceBaselineProjection> baselines = new HashMap<>();
        if (!outputKeys.isEmpty()) {
            LocalDate snapshotDay = LocalDate.ofInstant(context.getCompletedAt(), ZoneOffset.UTC);
            history.findLatestMedianPriceBaselines(outputKeys, snapshotDay.minusDays(7), snapshotDay)
                    .forEach(row -> baselines.put(row.getItemKey(), row));
        }

        List<CraftingOpportunity> opportunities = new ArrayList<>();
        for (CraftingRecipeEntity recipe : selectedRecipes) {
            if (!recipe.isSupported() || recipe.getReagents().isEmpty()) continue;
            long materialCost = 0;
            long maximumCraftableQuantity = Long.MAX_VALUE;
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
                maximumCraftableQuantity = Math.min(maximumCraftableQuantity,
                        cheapest.getAvailableQuantity() / reagent.quantity());
                materials.add(new MaterialCost(reagent.itemId(), cheapest.getItemName(), reagent.quantity(),
                        cheapest.getBuyoutPriceCopper(), cost, cheapest.getAvailableQuantity()));
            }
            if (!complete || materialCost <= 0) continue;
            List<CraftingMarketRow> outputItems = marketByItem.getOrDefault(recipe.getOutputItemId(), List.of());
            if (outputItems.size() != 1) continue;
            for (CraftingMarketRow output : outputItems) {
                PriceBaselineProjection baseline = baselines.get(output.getItemKey());
                if (baseline == null || baseline.getHistoryDays() < 3) continue;
                long salePrice = baseline.getMedianPriceCopper().setScale(0, RoundingMode.FLOOR).longValueExact();
                long grossRevenue = Math.multiplyExact(salePrice, recipe.getOutputQuantity());
                long netRevenue = BigDecimal.valueOf(grossRevenue)
                        .multiply(BigDecimal.valueOf(1 - auctionHouseCut))
                        .setScale(0, RoundingMode.FLOOR).longValueExact();
                long auctionHouseFee = Math.subtractExact(grossRevenue, netRevenue);
                long profit = Math.subtractExact(netRevenue, materialCost);
                double roi = (double) profit / materialCost;
                if (profit <= 0 || roi < minimumRoi) continue;
                opportunities.add(new CraftingOpportunity(recipe.getProfessionId(), recipe.getProfessionName(),
                        recipe.getRecipeKey(), recipe.getRecipeName(), output.getItemKey(), output.getItemId(),
                        output.getItemName(), recipe.getOutputQuantity(), materialCost, salePrice, netRevenue,
                        auctionHouseFee, profit, roi, baseline.getHistoryDays(), output.getBuyoutPriceCopper(),
                        output.getAvailableQuantity(), maximumCraftableQuantity, List.copyOf(materials)));
            }
        }
        opportunities.sort(Comparator.comparingLong(CraftingOpportunity::expectedProfitCopper).reversed());
        int from = (int) Math.min((long) page * size, opportunities.size());
        int to = Math.min(from + size, opportunities.size());
        return new CraftingPage(opportunities.subList(from, to), page, size, opportunities.size(),
                List.copyOf(selected), auctionHouseCut, context.getCompletedAt(), staleAfter.toSeconds());
    }

    private CraftingPage emptyPage(int page, int size, Collection<Integer> selected) {
        return emptyPage(page, size, selected == null ? List.of() : List.copyOf(selected), null);
    }

    private CraftingPage emptyPage(int page, int size, Collection<Integer> selected, Instant marketDataAt) {
        return new CraftingPage(List.of(), page, size, 0, selected == null ? List.of() : List.copyOf(selected),
                auctionHouseCut, marketDataAt, staleAfter.toSeconds());
    }

    private List<CraftingRecipeEntity> mergeSupportedRecipes(List<CraftingRecipeEntity> candidates) {
        Map<String, CraftingRecipeEntity> merged = new LinkedHashMap<>();
        for (CraftingRecipeEntity recipe : candidates) {
            if (!recipe.isSupported() || recipe.getReagents().isEmpty()) continue;
            String reagents = recipe.getReagents().stream()
                    .sorted(Comparator.comparingInt(CraftingReagent::itemId).thenComparingInt(CraftingReagent::quantity))
                    .map(reagent -> reagent.itemId() + ":" + reagent.quantity())
                    .collect(Collectors.joining(","));
            String signature = recipe.getProfessionId() + ":" + recipe.getOutputItemId() + ":" + reagents;
            CraftingRecipeEntity existing = merged.get(signature);
            if (existing == null || "BLIZZARD_API".equals(recipe.getSource())) {
                merged.put(signature, recipe);
            }
        }
        return List.copyOf(merged.values());
    }

    public record Profession(int id, String name) { }
    public record MaterialCost(int itemId, String name, int quantity, long unitBuyoutCopper, long totalCostCopper,
                               long availableQuantity) { }
    public record CraftingOpportunity(int professionId, String professionName, String recipeId, String recipeName,
                                      String outputItemKey, int outputItemId, String outputName, int outputQuantity,
                                      long materialCostCopper, long referencePriceCopper, long netRevenueCopper,
                                      long auctionHouseFeeCopper, long expectedProfitCopper, double roi, long historyDays,
                                      Long outputBuyoutPriceCopper, long outputAvailableQuantity,
                                      long maximumCraftableQuantity,
                                      List<MaterialCost> materials) { }
    public record CraftingPage(List<CraftingOpportunity> items, int page, int size, long total,
                               List<Integer> selectedProfessions, double auctionHouseCut, Instant marketDataAt,
                               long staleAfterSeconds) { }
}
