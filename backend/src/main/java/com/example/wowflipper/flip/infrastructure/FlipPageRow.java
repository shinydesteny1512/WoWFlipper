package com.example.wowflipper.flip.infrastructure;

import java.math.BigDecimal;
import java.time.Instant;

public interface FlipPageRow {
    String getItemKey();
    int getItemId();
    String getName();
    int getClassId();
    String getClassName();
    int getSubclassId();
    String getSubclassName();
    Integer getQuality();
    Long getIconFileId();
    long getAvailableQuantity();
    long getCurrentPriceCopper();
    Long getCurrentBuyoutPriceCopper();
    Long getCurrentBidPriceCopper();
    long getMaximumPurchasePriceCopper();
    Long getReferencePriceCopper();
    Long getNetSellPriceCopper();
    Long getExpectedProfitCopper();
    BigDecimal getRoi();
    long getHistoryDays();
    Instant getScannedAt();
    boolean getRecommended();
    boolean getStale();
    long getTotal();
    long getTotalExpectedProfitCopper();
}
