package com.example.wowflipper.flip.domain;

import java.math.BigDecimal;

public record BudgetPlanCandidate(
        String itemKey,
        int itemId,
        String name,
        Integer quality,
        Long iconFileId,
        long buyoutPriceCopper,
        long quantityAtPrice,
        long referencePriceCopper,
        long netSellPriceCopper,
        long expectedProfitCopper,
        BigDecimal roi,
        long historyDays
) {
}
