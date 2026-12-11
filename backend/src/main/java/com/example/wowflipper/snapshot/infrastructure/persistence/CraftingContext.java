package com.example.wowflipper.snapshot.infrastructure.persistence;

import java.time.Instant;

public interface CraftingContext {
    String getRealmKey();
    String getGameBuild();
    Instant getCompletedAt();
}
