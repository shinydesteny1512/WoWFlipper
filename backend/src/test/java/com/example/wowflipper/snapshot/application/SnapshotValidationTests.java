package com.example.wowflipper.snapshot.application;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.example.wowflipper.snapshot.domain.SnapshotExport;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class SnapshotValidationTests {
  private final SnapshotValidation validation = new SnapshotValidation();

  private SnapshotExport validExport() {
    var item = new SnapshotExport.SnapshotItem("2770", 2770, "Copper Ore", 7,
        "Trade Goods", 7, "Metal & Stone", 1, 8000, 100);
    var history = new SnapshotExport.DailyPrice("2770", LocalDate.now().minusDays(1),
        9000, 11000, 50);
    return new SnapshotExport(1, "realm:build:scan", "Realm", "16001",
        Instant.now().minusSeconds(10), "full", List.of(item), List.of(history));
  }

  @Test
  void acceptsCompleteFullScanWithHistory() {
    // given
    SnapshotExport export = validExport();

    // when
    assertDoesNotThrow(() -> validation.validate(export));
  }

  @Test
  void rejectsPartialScansAndUnknownSchema() {
    // given
    SnapshotExport valid = validExport();
    var partial = new SnapshotExport(1, valid.snapshotId(), valid.realm(), valid.gameBuild(),
        valid.completedAt(), "partial", valid.items(), valid.dailyPrices());
    var futureSchema = new SnapshotExport(2, valid.snapshotId(), valid.realm(), valid.gameBuild(),
        valid.completedAt(), "full", valid.items(), valid.dailyPrices());
    // when
    IllegalArgumentException partialException = assertThrows(IllegalArgumentException.class,
        () -> validation.validate(partial));
    IllegalArgumentException schemaException = assertThrows(IllegalArgumentException.class,
        () -> validation.validate(futureSchema));

    // then
    assertTrue(partialException.getMessage().contains("full"));
    assertTrue(schemaException.getMessage().contains("schema"));
  }

  @Test
  void rejectsDuplicateVariantKeys() {
    // given
    SnapshotExport valid = validExport();
    var duplicated = new SnapshotExport(1, valid.snapshotId(), valid.realm(), valid.gameBuild(),
        valid.completedAt(), "full", List.of(valid.items().getFirst(), valid.items().getFirst()), List.of());
    // when
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
        () -> validation.validate(duplicated));

    // then
    assertTrue(exception.getMessage().contains("duplicate"));
  }

  @Test
  void rejectsUnsupportedCompletionTimes() {
    // given
    SnapshotExport valid = validExport();
    var tooOld = new SnapshotExport(1, valid.snapshotId(), valid.realm(), valid.gameBuild(),
        Instant.parse("2019-12-31T23:59:59Z"), "full", valid.items(), valid.dailyPrices());
    var tooFarInFuture = new SnapshotExport(1, valid.snapshotId(), valid.realm(), valid.gameBuild(),
        Instant.now().plusSeconds(600), "full", valid.items(), valid.dailyPrices());

    // when
    IllegalArgumentException oldException = assertThrows(IllegalArgumentException.class,
        () -> validation.validate(tooOld));
    IllegalArgumentException futureException = assertThrows(IllegalArgumentException.class,
        () -> validation.validate(tooFarInFuture));

    // then
    assertTrue(oldException.getMessage().contains("completion"));
    assertTrue(futureException.getMessage().contains("completion"));
  }

  @Test
  void rejectsInvalidItemAndPriceHistoryValues() {
    // given
    SnapshotExport valid = validExport();
    var invalidItem = new SnapshotExport.SnapshotItem("2770", 0, "Copper Ore", 7,
        "Trade Goods", 7, "Metal & Stone", 1, 8000, 100);
    var badItemExport = new SnapshotExport(1, "realm:build:scan", "Realm", "16001",
        valid.completedAt(), "full", List.of(invalidItem), List.of());
    var invalidHistory = new SnapshotExport.DailyPrice("2770", LocalDate.now(),
        11_000, 10_000, 50);
    var badHistoryExport = new SnapshotExport(1, valid.snapshotId(), valid.realm(), valid.gameBuild(),
        valid.completedAt(), "full", valid.items(), List.of(invalidHistory));

    // when
    IllegalArgumentException itemException = assertThrows(IllegalArgumentException.class,
        () -> validation.validate(badItemExport));
    IllegalArgumentException historyException = assertThrows(IllegalArgumentException.class,
        () -> validation.validate(badHistoryExport));

    // then
    assertTrue(itemException.getMessage().contains("item"));
    assertTrue(historyException.getMessage().contains("price"));
  }

  @Test
  void rejectsPriceLevelQuantityGreaterThanTheSnapshotQuantity() {
    // given
    var item = new SnapshotExport.SnapshotItem("2770", 2770, "Copper Ore", 7,
        "Trade Goods", 7, "Metal & Stone", 1, null, 1500, 1,
        1500L, null, List.of(new SnapshotExport.BuyoutPriceLevel(1500, 3000, 2)));
    SnapshotExport export = new SnapshotExport(1, "realm:build:price-levels", "Realm", "16001",
        Instant.now().minusSeconds(10), "full", List.of(item), List.of());

    // when
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
        () -> validation.validate(export));

    // then
    assertTrue(exception.getMessage().contains("quantity"));
  }
}
