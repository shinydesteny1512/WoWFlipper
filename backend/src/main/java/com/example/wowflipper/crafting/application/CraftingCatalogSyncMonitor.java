package com.example.wowflipper.crafting.application;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class CraftingCatalogSyncMonitor {
    private final AtomicReference<SyncProgress> progress = new AtomicReference<>(
            new SyncProgress("idle", "Ready", 0, 0, 0, Instant.now()));

    public boolean start() {
        SyncProgress current = progress.get();
        if ("running".equals(current.state())) return false;
        return progress.compareAndSet(current, new SyncProgress("running", "Discovering selected Blizzard profession recipes",
                0, 0, 0, Instant.now()));
    }

    public void update(String message, int processed, int total, int stored) {
        progress.updateAndGet(current -> new SyncProgress("running", message, processed, total, stored, Instant.now()));
    }

    public void complete(int discovered, int stored) {
        progress.updateAndGet(current -> new SyncProgress("completed",
                "Loaded " + stored + " Blizzard recipes from " + discovered + " catalog entries",
                discovered, discovered, stored, Instant.now()));
    }

    public void fail(String message) {
        progress.updateAndGet(current -> new SyncProgress("failed", message, current.processed(), current.total(),
                current.recipesStored(), Instant.now()));
    }

    public SyncProgress current() {
        return progress.get();
    }

    public record SyncProgress(String state, String message, int processed, int total,
                               int recipesStored, Instant updatedAt) { }
}
