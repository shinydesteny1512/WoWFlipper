package com.example.wowflipper.snapshot.infrastructure.persistence;

import java.time.LocalDate;

public interface SnapshotPriceAnomalyRow {
    String getItemKey();
    int getItemId();
    String getName();
    String getBidAnomalyType();
    Long getBidPriceCopper();
    String getPriceAnomalyType();
    Long getBuyoutPriceCopper();
    Long getAnomalyReferencePriceCopper();
    int getAnomalyHistoryDays();
    Long getAnomalyLowThresholdCopper();
    Long getAnomalyHighThresholdCopper();
    String getHistoryAnomalyType();
    int getExcludedHistoryPointCount();
    Long getHistoryAnomalyPriceCopper();
    LocalDate getHistoryAnomalyDay();
}
