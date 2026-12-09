package com.example.wowflipper.snapshot.infrastructure.persistence;

import com.example.wowflipper.snapshot.domain.SnapshotExport.DailyPrice;

import java.util.List;

public interface DailyPriceHistoryBatchOperations {
    void upsertBatch(Long realmId, List<DailyPrice> prices);
    void deleteBatch(Long realmId, List<DailyPrice> prices);
}
