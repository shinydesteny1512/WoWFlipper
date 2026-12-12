package com.example.wowflipper.snapshot.api;

import com.example.wowflipper.snapshot.application.SnapshotImportService;
import com.example.wowflipper.snapshot.application.SnapshotImportService.SyncResult;
import com.example.wowflipper.snapshot.application.SnapshotSyncMonitor;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;

@RestController
@RequestMapping("/api/snapshots")
@RequiredArgsConstructor
public class SnapshotController {
    private final SnapshotImportService importer;
    private final SnapshotSyncMonitor monitor;

    @PostMapping("/sync")
    public SyncResult sync() {
        return importer.syncLatest();
    }

    @GetMapping("/sync/status")
    public SnapshotSyncMonitor.SyncProgress syncStatus() {
        return monitor.current();
    }

    @GetMapping("/latest")
    public Object latest() {
        return importer.latestSnapshot()
                .<Object>map(snapshot -> Map.ofEntries(
                        Map.entry("status", "ready"),
                        Map.entry("snapshotId", snapshot.snapshotId()),
                        Map.entry("realm", snapshot.realm()),
                        Map.entry("gameBuild", snapshot.gameBuild()),
                        Map.entry("completedAt", snapshot.completedAt()),
                        Map.entry("importedAt", snapshot.importedAt()),
                        Map.entry("itemCount", snapshot.itemCount()),
                        Map.entry("scanType", snapshot.scanType()),
                        Map.entry("stale", snapshot.completedAt().isBefore(Instant.now().minus(Duration.ofHours(24)))),
                        Map.entry("priceAnomalyCount", snapshot.priceAnomalyCount()),
                        Map.entry("insufficientHistoryItemCount", snapshot.insufficientHistoryItemCount()),
                        Map.entry("priceAnomalies", snapshot.priceAnomalies())
                ))
                .orElseGet(() -> Map.of("status", "empty", "message", "No snapshot has been imported yet"));
    }
}
