package com.example.wowflipper.snapshot.application;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

@Component
public class SnapshotSyncMonitor {
    private final AtomicReference<SyncProgress> progress = new AtomicReference<>(
            new SyncProgress("idle", "idle", "Ready", 0, 0, 0, 0, null, Instant.now()));

    public boolean start() {
        SyncProgress current = progress.get();
        if ("running".equals(current.state())) return false;
        Instant now = Instant.now();
        return progress.compareAndSet(current,
                new SyncProgress("running", "starting", "Preparing synchronization", 0, 0, 0, 0, now, now));
    }

    public void update(String phase, String message, int percent, long processed, long total) {
        progress.updateAndGet(current -> new SyncProgress("running", phase, message,
                Math.clamp(percent, 0, 99), processed, total, current.priceAnomalyCount(), current.startedAt(), Instant.now()));
    }

    public void setPriceAnomalyCount(int count) {
        progress.updateAndGet(current -> new SyncProgress(current.state(), current.phase(), current.message(),
                current.progressPercent(), current.processed(), current.total(), count, current.startedAt(), Instant.now()));
    }

    public void complete(String message) {
        progress.updateAndGet(current -> new SyncProgress("completed", "completed", message,
                100, current.total(), current.total(), current.priceAnomalyCount(), current.startedAt(), Instant.now()));
    }

    public void fail(String message) {
        progress.updateAndGet(current -> new SyncProgress("failed", current.phase(), message,
                current.progressPercent(), current.processed(), current.total(), current.priceAnomalyCount(), current.startedAt(), Instant.now()));
    }

    public SyncProgress current() {
        return progress.get();
    }

    public record SyncProgress(String state, String phase, String message, int progressPercent,
                               long processed, long total, int priceAnomalyCount, Instant startedAt, Instant updatedAt) {
    }
}
