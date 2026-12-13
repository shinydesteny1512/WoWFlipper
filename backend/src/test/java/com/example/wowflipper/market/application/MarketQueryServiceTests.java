package com.example.wowflipper.market.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.example.wowflipper.market.infrastructure.CategoryRow;
import com.example.wowflipper.market.infrastructure.MarketJpaRepository;
import com.example.wowflipper.market.infrastructure.MarketGroupKey;
import com.example.wowflipper.market.infrastructure.MarketRow;
import com.example.wowflipper.market.infrastructure.BattleNetItemMediaResolver;
import com.example.wowflipper.snapshot.infrastructure.persistence.DailyPriceHistoryJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.PriceHistoryProjection;
import com.example.wowflipper.shared.ApplicationException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

class MarketQueryServiceTests {
  private final MarketJpaRepository market = mock(MarketJpaRepository.class);
  private final DailyPriceHistoryJpaRepository history = mock(DailyPriceHistoryJpaRepository.class);
  private final BattleNetItemMediaResolver metadata = mock(BattleNetItemMediaResolver.class);
  private final MarketQueryService service = new MarketQueryService(market, history, metadata);

  @Test
  void mapsCategoriesFromRepositoryRows() {
    // given
    CategoryRow row = mock(CategoryRow.class);
    when(row.getClassId()).thenReturn(7);
    when(row.getClassName()).thenReturn("Trade Goods");
    when(row.getSubclassId()).thenReturn(7);
    when(row.getSubclassName()).thenReturn("Metal & Stone");
    when(market.findLatestCategories()).thenReturn(List.of(row));

    // when
    var categories = service.categories();

    // then
    assertEquals(1, categories.size());
    assertEquals("Metal & Stone", categories.getFirst().subclassName());
  }

  @Test
  void mapsPagedItemsFromRepositoryRows() {
    // given
    MarketRow row = marketRow();
    when(market.findLatestItems(null, null, null, "name", PageRequest.of(0, 20)))
        .thenReturn(new PageImpl<>(List.of(row)));

    // when
    var page = service.items(null, null, null, "name", 0, 20);

    // then
    assertEquals(1, page.items().size());
    assertEquals("2770", page.items().getFirst().itemKey());
    assertEquals(1, page.total());
  }

  @Test
  void mapsPagedItemGroupsAndPreservesVariantKeys() {
    // given
    MarketGroupKey groupKey = mock(MarketGroupKey.class);
    when(groupKey.getSnapshotId()).thenReturn("snapshot-1");
    when(groupKey.getItemId()).thenReturn(2770);
    when(market.findLatestItemGroups(null, null, null, "name", PageRequest.of(0, 20)))
        .thenReturn(new PageImpl<>(List.of(groupKey), PageRequest.of(0, 20), 1));

    MarketRow firstVariant = marketRow();
    when(firstVariant.getItemKey()).thenReturn("g:2770:15");
    when(firstVariant.getUnitPriceCopper()).thenReturn(7_000L);
    when(firstVariant.getAvailableQuantity()).thenReturn(2L);
    MarketRow secondVariant = marketRow();
    when(secondVariant.getItemKey()).thenReturn("g:2770:16");
    when(secondVariant.getUnitPriceCopper()).thenReturn(8_000L);
    when(secondVariant.getAvailableQuantity()).thenReturn(3L);
    when(market.findItemsForGroups("snapshot-1", List.of(2770)))
        .thenReturn(List.of(firstVariant, secondVariant));

    // when
    var page = service.itemGroups(null, null, null, "name", 0, 20);

    // then
    assertEquals(1, page.total());
    assertEquals(1, page.groups().size());
    assertEquals(7_000L, page.groups().getFirst().lowestPriceCopper());
    assertEquals(5L, page.groups().getFirst().availableQuantity());
    assertEquals(List.of("g:2770:15", "g:2770:16"),
        page.groups().getFirst().variants().stream().map(item -> item.itemKey()).toList());
  }

  @Test
  void rejectsInvalidPagingArguments() {
    // given
    int negativePage = -1;

    // when
    ApplicationException exception = assertThrows(ApplicationException.class,
        () -> service.items(null, null, null, "name", negativePage, 20));

    // then
    assertEquals(ApplicationException.Code.BAD_REQUEST, exception.getCode());
  }

  @Test
  void returnsAnItemWhenFound() {
    // given
    MarketRow row = marketRow();
    when(market.findLatestItem("2770")).thenReturn(Optional.of(row));

    // when
    var item = service.item("2770");

    // then
    assertEquals("Copper Ore", item.name());
    assertEquals(8_000, item.unitPriceCopper());
  }

  @Test
  void enrichesDisplayMetadataWithoutChangingVariantIdentity() {
    // given
    String variantKey = "g:19019:45";
    MarketRow row = marketRow();
    when(row.getItemKey()).thenReturn(variantKey);
    when(market.findLatestItem(variantKey)).thenReturn(Optional.of(row));
    when(metadata.resolveItemMetadata(2770)).thenReturn(Optional.of(
        new BattleNetItemMediaResolver.ItemMetadata("Thunderfury",
            new BattleNetItemMediaResolver.ItemCategory(2, "Weapon"),
            new BattleNetItemMediaResolver.ItemCategory(7, "One-Handed Swords"))));

    // when
    var item = service.item(variantKey);

    // then
    assertEquals(variantKey, item.itemKey());
    assertEquals("Thunderfury", item.name());
    assertEquals("Weapon", item.className());
    assertEquals("One-Handed Swords", item.subclassName());
  }

  @Test
  void reportsMissingItem() {
    // given
    when(market.findLatestItem("missing")).thenReturn(Optional.empty());

    // when
    ApplicationException exception = assertThrows(ApplicationException.class, () -> service.item("missing"));

    // then
    assertEquals(ApplicationException.Code.NOT_FOUND, exception.getCode());
  }

  @Test
  void mapsPriceHistoryRows() {
    // given
    MarketRow row = marketRow();
    when(market.findLatestItem("2770")).thenReturn(Optional.of(row));
    PriceHistoryProjection point = mock(PriceHistoryProjection.class);
    when(point.getDay()).thenReturn(LocalDate.parse("2026-12-01"));
    when(point.getMinPriceCopper()).thenReturn(7_000L);
    when(point.getMaxPriceCopper()).thenReturn(9_000L);
    when(point.getAvailableQuantity()).thenReturn(100L);
    when(history.findLatestHistory("2770")).thenReturn(List.of(point));

    // when
    var points = service.history("2770");

    // then
    assertEquals(1, points.size());
    assertEquals(7_000, points.getFirst().minPriceCopper());
  }

  @Test
  void reportsHistoryForMissingItem() {
    // given
    when(market.findLatestItem("missing")).thenReturn(Optional.empty());

    // when
    ApplicationException exception = assertThrows(ApplicationException.class, () -> service.history("missing"));

    // then
    assertEquals(ApplicationException.Code.NOT_FOUND, exception.getCode());
  }

  private MarketRow marketRow() {
    MarketRow row = mock(MarketRow.class);
    when(row.getItemKey()).thenReturn("2770");
    when(row.getItemId()).thenReturn(2770);
    when(row.getItemName()).thenReturn("Copper Ore");
    when(row.getClassId()).thenReturn(7);
    when(row.getClassName()).thenReturn("Trade Goods");
    when(row.getSubclassId()).thenReturn(7);
    when(row.getSubclassName()).thenReturn("Metal & Stone");
    when(row.getQuality()).thenReturn(1);
    when(row.getUnitPriceCopper()).thenReturn(8_000L);
    when(row.getAvailableQuantity()).thenReturn(100L);
    when(row.getCompletedAt()).thenReturn(Instant.parse("2026-12-08T12:00:00Z"));
    return row;
  }
}
