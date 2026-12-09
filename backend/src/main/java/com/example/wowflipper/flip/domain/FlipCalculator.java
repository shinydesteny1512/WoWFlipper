package com.example.wowflipper.flip.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class FlipCalculator {
    private FlipCalculator() {
    }

    public static Valuation calculate(long currentPriceCopper, Double medianDailyLowCopper,
                                      long validDays, double auctionHouseCut, double minimumRoi, boolean stale) {
        if (currentPriceCopper <= 0) throw new IllegalArgumentException("Current price must be positive");
        if (auctionHouseCut < 0 || auctionHouseCut >= 1)
            throw new IllegalArgumentException("Auction house cut must be in [0, 1)");
        if (minimumRoi < 0) throw new IllegalArgumentException("Minimum ROI must be non-negative");
        if (medianDailyLowCopper == null || validDays < 3) {
            return new Valuation(null, null, null, null, validDays, false, stale);
        }

        long referencePrice = BigDecimal.valueOf(medianDailyLowCopper).setScale(0, RoundingMode.HALF_UP).longValueExact();
        long netSellPrice = BigDecimal.valueOf(referencePrice)
                .multiply(BigDecimal.valueOf(1 - auctionHouseCut))
                .setScale(0, RoundingMode.DOWN)
                .longValueExact();
        long expectedProfit = netSellPrice - currentPriceCopper;
        BigDecimal roi = BigDecimal.valueOf(expectedProfit)
                .divide(BigDecimal.valueOf(currentPriceCopper), 6, RoundingMode.HALF_UP);
        boolean recommended = expectedProfit > 0 && roi.doubleValue() >= minimumRoi && !stale;
        return new Valuation(referencePrice, netSellPrice, expectedProfit, roi, validDays, recommended, stale);
    }

    public record Valuation(Long referencePriceCopper, Long netSellPriceCopper, Long expectedProfitCopper,
                            BigDecimal roi, long validDays, boolean recommended, boolean stale) {
    }
}
