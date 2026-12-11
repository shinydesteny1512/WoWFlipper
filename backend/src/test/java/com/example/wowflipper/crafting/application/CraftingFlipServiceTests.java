package com.example.wowflipper.crafting.application;

import com.example.wowflipper.crafting.infrastructure.CraftingMarketRepository;
import com.example.wowflipper.crafting.infrastructure.CraftingMarketRow;
import com.example.wowflipper.crafting.infrastructure.BlizzardProfessionCatalogClient;
import com.example.wowflipper.shared.CraftingReagent;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingContext;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingProfessionRow;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.DailyPriceHistoryJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.PriceBaselineProjection;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class CraftingFlipServiceTests {
    private final CraftingRecipeJpaRepository recipes = mock(CraftingRecipeJpaRepository.class);
    private final CraftingMarketRepository market = mock(CraftingMarketRepository.class);
    private final DailyPriceHistoryJpaRepository history = mock(DailyPriceHistoryJpaRepository.class);

    @Test
    void calculatesCraftingProfitFromBuyoutCostAndSevenDayMedian() {
        // given
        CraftingContext context = mock(CraftingContext.class);
        when(context.getRealmKey()).thenReturn("Realm");
        when(context.getGameBuild()).thenReturn("16001");
        Instant marketDataAt = Instant.parse("2026-12-06T00:00:00Z");
        when(context.getCompletedAt()).thenReturn(marketDataAt);
        when(recipes.findLatestContext()).thenReturn(context);
        when(recipes.findForProfessions("Realm", "16001", List.of(164))).thenReturn(List.of(
                new CraftingRecipeEntity("Realm", "16001", 164, "Blacksmithing", "42", "Steel Sword",
                        123, 2, true, List.of(new CraftingReagent(456, 5))),
                new CraftingRecipeEntity("Realm", "16001", 164, "Blacksmithing", "blizzard:42", "Steel Sword API",
                        123, 2, true, List.of(new CraftingReagent(456, 5)), "BLIZZARD_API")));
        CraftingMarketRow output = marketRow("output", 123, "Steel Sword", 1_000L);
        when(output.getAvailableQuantity()).thenReturn(15L);
        CraftingMarketRow reagent = marketRow("reagent", 456, "Steel Bar", 100L);
        when(reagent.getAvailableQuantity()).thenReturn(50L);
        when(market.findLatestItemsByItemIds(Set.of(123, 456))).thenReturn(List.of(output, reagent));
        PriceBaselineProjection baseline = mock(PriceBaselineProjection.class);
        when(baseline.getItemKey()).thenReturn("output");
        when(baseline.getHistoryDays()).thenReturn(7L);
        when(baseline.getMedianPriceCopper()).thenReturn(BigDecimal.valueOf(10_001.99));
        when(history.findLatestMedianPriceBaselines(List.of("output"),
                java.time.LocalDate.of(2026, 11, 29), java.time.LocalDate.of(2026, 12, 6)))
                .thenReturn(List.of(baseline));
        CraftingFlipService service = new CraftingFlipService(recipes, market, history, 0.05, 0.10);

        // when
        var result = service.flips(List.of(164), 0, 25);

        // then
        assertEquals(1, result.total());
        assertEquals(500, result.items().getFirst().materialCostCopper());
        assertEquals(19_001, result.items().getFirst().netRevenueCopper());
        assertEquals(1_001, result.items().getFirst().auctionHouseFeeCopper());
        assertEquals(18_501, result.items().getFirst().expectedProfitCopper());
        assertEquals(37.002, result.items().getFirst().roi(), 0.0001);
        assertEquals(10_001, result.items().getFirst().referencePriceCopper());
        assertEquals(1_000, result.items().getFirst().outputBuyoutPriceCopper());
        assertEquals(15, result.items().getFirst().outputAvailableQuantity());
        assertEquals(10, result.items().getFirst().maximumCraftableQuantity());
        assertEquals(50, result.items().getFirst().materials().getFirst().availableQuantity());
        assertEquals(0.05, result.auctionHouseCut());
        assertEquals(marketDataAt, result.marketDataAt());
        assertEquals(86_400, result.staleAfterSeconds());
        assertEquals("output", result.items().getFirst().outputItemKey());
        assertEquals("Steel Sword API", result.items().getFirst().recipeName());
    }

    @Test
    void includesBlizzardProfessionsAlongsideAddOnProfessions() {
        // given
        var localProfession = mock(CraftingProfessionRow.class);
        when(localProfession.getProfessionId()).thenReturn(164);
        when(localProfession.getProfessionName()).thenReturn("Blacksmithing from add-on");
        when(recipes.findLatestProfessions()).thenReturn(List.of(localProfession));
        BlizzardProfessionCatalogClient catalog = mock(BlizzardProfessionCatalogClient.class);
        when(catalog.professions()).thenReturn(List.of(
                new BlizzardProfessionCatalogClient.ProfessionSummary(164, "Blacksmithing"),
                new BlizzardProfessionCatalogClient.ProfessionSummary(171, "Alchemy")));
        CraftingFlipService service = new CraftingFlipService(recipes, market, history, 0.05, 0.10, catalog);

        // when
        var result = service.professions();

        // then
        assertEquals(List.of(new CraftingFlipService.Profession(171, "Alchemy"),
                new CraftingFlipService.Profession(164, "Blacksmithing")), result);
    }

    private CraftingMarketRow marketRow(String key, int itemId, String name, Long buyout) {
        CraftingMarketRow row = mock(CraftingMarketRow.class);
        when(row.getItemKey()).thenReturn(key);
        when(row.getItemId()).thenReturn(itemId);
        when(row.getItemName()).thenReturn(name);
        when(row.getBuyoutPriceCopper()).thenReturn(buyout);
        when(row.getCompletedAt()).thenReturn(Instant.parse("2026-12-09T12:00:00Z"));
        return row;
    }
}
