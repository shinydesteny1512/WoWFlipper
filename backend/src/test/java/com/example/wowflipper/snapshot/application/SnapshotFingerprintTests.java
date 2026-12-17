package com.example.wowflipper.snapshot.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import com.example.wowflipper.snapshot.domain.SnapshotExport;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class SnapshotFingerprintTests {
  private final SnapshotFingerprint fingerprint = new SnapshotFingerprint();

  @Test
  void fingerprintDoesNotDependOnTableIterationOrder() {
    // given
    var firstItem = new SnapshotExport.SnapshotItem("2770", 2770, "Copper Ore", 7,
        "Trade Goods", 7, "Metal & Stone", 1, 8000, 100);
    var secondItem = new SnapshotExport.SnapshotItem("2771", 2771, "Tin Ore", 7,
        "Trade Goods", 7, "Metal & Stone", 1, 9000, 80);
    var firstHistory = new SnapshotExport.DailyPrice("2770", LocalDate.parse("2026-12-01"),
        7000, 9000, 50);
    var secondHistory = new SnapshotExport.DailyPrice("2771", LocalDate.parse("2026-12-02"),
        8500, 10000, 60);
    var first = new SnapshotExport(1, "realm:scan", "Realm", "16001", Instant.parse("2026-12-06T12:00:00Z"),
        "full", List.of(firstItem, secondItem), List.of(firstHistory, secondHistory));
    var reordered = new SnapshotExport(1, "realm:scan", "Realm", "16001", first.completedAt(),
        "full", List.of(secondItem, firstItem), List.of(secondHistory, firstHistory));

    // when
    String firstFingerprint = fingerprint.sha256(first);
    String reorderedFingerprint = fingerprint.sha256(reordered);

    // then
    assertEquals(firstFingerprint, reorderedFingerprint);
  }

  @Test
  void fingerprintIncludesBuyoutPriceLevelsButKeepsTheirOrderIrrelevant() {
    // given
    var firstLevel = new SnapshotExport.BuyoutPriceLevel(1_000, 3_000, 3);
    var secondLevel = new SnapshotExport.BuyoutPriceLevel(1_500, 3_000, 2);
    var item = new SnapshotExport.SnapshotItem("2770", 2770, "Copper Ore", 7,
        "Trade Goods", 7, "Metal & Stone", 1, null, 1_000, 5, 1_000L, null,
        List.of(firstLevel, secondLevel));
    var reorderedItem = new SnapshotExport.SnapshotItem("2770", 2770, "Copper Ore", 7,
        "Trade Goods", 7, "Metal & Stone", 1, null, 1_000, 5, 1_000L, null,
        List.of(secondLevel, firstLevel));
    var withoutLevels = new SnapshotExport.SnapshotItem("2770", 2770, "Copper Ore", 7,
        "Trade Goods", 7, "Metal & Stone", 1, null, 1_000, 5, 1_000L, null);
    var first = new SnapshotExport(1, "realm:scan", "Realm", "16001", Instant.parse("2026-12-06T12:00:00Z"),
        "full", List.of(item), List.of());
    var reordered = new SnapshotExport(1, "realm:scan", "Realm", "16001", first.completedAt(),
        "full", List.of(reorderedItem), List.of());
    var legacy = new SnapshotExport(1, "realm:scan", "Realm", "16001", first.completedAt(),
        "full", List.of(withoutLevels), List.of());

    // when
    String firstFingerprint = fingerprint.sha256(first);

    // then
    assertEquals(firstFingerprint, fingerprint.sha256(reordered));
    org.junit.jupiter.api.Assertions.assertNotEquals(firstFingerprint, fingerprint.sha256(legacy));
  }
}
