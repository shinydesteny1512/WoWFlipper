package com.example.wowflipper.snapshot.infrastructure.persistence;

import com.example.wowflipper.snapshot.domain.SnapshotExport.SnapshotItem;

import java.util.List;

public interface SnapshotItemBatchOperations {
    void insertBatch(String snapshotId, List<SnapshotItem> items);
    void applyPriceAnomalies(String snapshotId, List<SnapshotItem> items);
}
