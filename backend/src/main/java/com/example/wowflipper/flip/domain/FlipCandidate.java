package com.example.wowflipper.flip.domain;

import java.math.BigDecimal;
import java.time.Instant;

public record FlipCandidate(
        String itemKey,
        int itemId,
        String name,
        int classId,
        String className,
        int subclassId,
        String subclassName,
        Integer quality,
        long availableQuantity,
        long currentPriceCopper,
        Long referencePriceCopper,
        Long netSellPriceCopper,
        Long expectedProfitCopper,
        BigDecimal roi,
        long historyDays,
        Instant scannedAt,
        boolean recommended,
        boolean stale,
        Long iconFileId,
        Long currentBuyoutPriceCopper,
        Long currentBidPriceCopper,
        long maximumPurchasePriceCopper
) {
}
