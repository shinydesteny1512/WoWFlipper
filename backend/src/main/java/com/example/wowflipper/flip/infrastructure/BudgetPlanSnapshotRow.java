package com.example.wowflipper.flip.infrastructure;

import java.time.Instant;

public interface BudgetPlanSnapshotRow {
    Instant getScannedAt();
    boolean getHasPriceLevels();
}
