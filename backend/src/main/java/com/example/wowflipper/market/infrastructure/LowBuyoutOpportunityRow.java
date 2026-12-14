package com.example.wowflipper.market.infrastructure;

import java.math.BigDecimal;

public interface LowBuyoutOpportunityRow {
    String getItemKey();
    int getItemId();
    String getName();
    Integer getQuality();
    Long getIconFileId();
    long getAvailableQuantity();
    long getBuyoutPriceCopper();
    long getReferencePriceCopper();
    BigDecimal getDiscountRatio();
    int getHistoryDays();
    long getNetSellPriceCopper();
    long getExpectedProfitCopper();
    BigDecimal getRoi();
    long getTotal();
}
