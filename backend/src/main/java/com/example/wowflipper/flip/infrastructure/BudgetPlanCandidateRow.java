package com.example.wowflipper.flip.infrastructure;

import java.math.BigDecimal;
import java.time.Instant;

public interface BudgetPlanCandidateRow {
    String getItemKey();
    int getItemId();
    String getName();
    Integer getQuality();
    Long getIconFileId();
    long getBuyoutPriceCopper();
    long getQuantityAtPrice();
    long getReferencePriceCopper();
    long getNetSellPriceCopper();
    long getExpectedProfitCopper();
    BigDecimal getRoi();
    long getHistoryDays();
    Instant getScannedAt();
}
