package com.example.wowflipper.snapshot.infrastructure.persistence;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.Test;
import java.time.LocalDate;

class DailyPriceHistoryEntityTests {
  @Test
  void mergesDailyExtremesAndQuantity() {
    // given
    GameRealmEntity realm = new GameRealmEntity("Test Realm", "16001");
    DailyPriceHistoryEntity history = new DailyPriceHistoryEntity(realm, "2770",
        LocalDate.parse("2026-12-01"), 8_000, 10_000, 40);

    // when
    history.merge(7_500, 11_000, 55);

    // then
    assertEquals(7_500, history.getMinPriceCopper());
    assertEquals(11_000, history.getMaxPriceCopper());
    assertEquals(55, history.getAvailableQuantity());
  }

  @Test
  void keepsBetterExistingDailyExtremesAndQuantity() {
    // given
    GameRealmEntity realm = new GameRealmEntity("Test Realm", "16001");
    DailyPriceHistoryEntity history = new DailyPriceHistoryEntity(realm, "2770",
        LocalDate.parse("2026-12-01"), 8_000, 10_000, 40);

    // when
    history.merge(8_500, 9_500, 20);

    // then
    assertEquals(8_000, history.getMinPriceCopper());
    assertEquals(10_000, history.getMaxPriceCopper());
    assertEquals(40, history.getAvailableQuantity());
  }

  @Test
  void comparesCompositeHistoryKeysByAllParts() {
    // given
    var first = new DailyPriceHistoryKey(1L, "2770", LocalDate.parse("2026-12-01"));
    var same = new DailyPriceHistoryKey(1L, "2770", LocalDate.parse("2026-12-01"));
    var differentDay = new DailyPriceHistoryKey(1L, "2770", LocalDate.parse("2026-12-02"));

    // when
    boolean equal = first.equals(same);
    boolean unequal = first.equals(differentDay);

    // then
    assertTrue(equal);
    assertFalse(unequal);
      assertEquals(first, first);
    assertEquals(first.hashCode(), same.hashCode());
    assertNotEquals(first, "not a history key");
  }

  @Test
  void comparesSnapshotItemKeysBySnapshotAndVariant() {
    // given
    var first = new SnapshotItemId("scan-1", "i:2770:0");
    var same = new SnapshotItemId("scan-1", "i:2770:0");
    var differentVariant = new SnapshotItemId("scan-1", "i:2770:1");

    // when
    boolean equal = first.equals(same);
    boolean unequal = first.equals(differentVariant);

    // then
    assertTrue(equal);
    assertFalse(unequal);
    assertTrue(first.equals(first));
    assertEquals(first.hashCode(), same.hashCode());
    assertNotEquals(first, null);
  }
}
