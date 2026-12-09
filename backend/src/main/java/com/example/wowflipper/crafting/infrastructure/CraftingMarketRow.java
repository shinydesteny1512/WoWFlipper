package com.example.wowflipper.crafting.infrastructure;

import java.time.Instant;

public interface CraftingMarketRow {
    String getItemKey();
    int getItemId();
    String getItemName();
    Long getBuyoutPriceCopper();
    long getAvailableQuantity();
    Instant getCompletedAt();
}
