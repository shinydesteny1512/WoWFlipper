package com.example.wowflipper.flip.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import org.junit.jupiter.api.Test;

class FlipCalculatorTests {
  @Test
  void appliesAhCutAndRequiresTenPercentRoi() {
    // given
    long currentPrice = 8_000;
    double referencePrice = 10_000;

    // when
    var result = FlipCalculator.calculate(currentPrice, referencePrice, 7, 0.05, 0.10, false);

    // then
    assertEquals(10_000L, result.referencePriceCopper());
    assertEquals(9_500L, result.netSellPriceCopper());
    assertEquals(1_500L, result.expectedProfitCopper());
    assertEquals(0.1875d, result.roi().doubleValue(), 0.000001d);
    assertTrue(result.recommended());
  }

  @Test
  void requiresEnoughHistoryAndFreshScan() {
    // given
    long currentPrice = 100;
    double referencePrice = 1_000;

    // when
    var insufficient = FlipCalculator.calculate(currentPrice, referencePrice, 2, 0.05, 0.10, false);
    var stale = FlipCalculator.calculate(currentPrice, referencePrice, 7, 0.05, 0.10, true);

    // then
    assertNull(insufficient.referencePriceCopper());
    assertFalse(insufficient.recommended());
    assertTrue(stale.stale());
    assertFalse(stale.recommended());
  }

  @Test
  void neverRecommendsNegativeProfit() {
    // given
    long currentPrice = 10_000;
    double referencePrice = 10_000;

    // when
    var result = FlipCalculator.calculate(currentPrice, referencePrice, 7, 0.05, 0.10, false);

    // then
    assertEquals(-500L, result.expectedProfitCopper());
    assertFalse(result.recommended());
  }

  @Test
  void rejectsInvalidPriceAndAuctionHouseCut() {
    // given
    long invalidPrice = 0;
    double invalidCut = 1.0;

    // when
    IllegalArgumentException priceException = assertThrows(IllegalArgumentException.class,
        () -> FlipCalculator.calculate(invalidPrice, 10_000d, 7, 0.05, 0.10, false));
    IllegalArgumentException cutException = assertThrows(IllegalArgumentException.class,
        () -> FlipCalculator.calculate(1_000, 10_000d, 7, invalidCut, 0.10, false));

    // then
    assertEquals("Current price must be positive", priceException.getMessage());
    assertEquals("Auction house cut must be in [0, 1)", cutException.getMessage());
  }

  @Test
  void rejectsNegativeMinimumRoi() {
    // given
    double negativeMinimumRoi = -0.01;

    // when
    IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
        () -> FlipCalculator.calculate(1_000, 10_000d, 7, 0.05, negativeMinimumRoi, false));

    // then
    assertEquals("Minimum ROI must be non-negative", exception.getMessage());
  }
}
