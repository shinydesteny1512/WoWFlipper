package com.example.wowflipper.snapshot.infrastructure.persistence;

import java.math.BigDecimal;

public interface PriceBaselineProjection {
    String getItemKey();
    long getHistoryDays();
    BigDecimal getMedianPriceCopper();
}
