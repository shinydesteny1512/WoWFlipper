package com.example.wowflipper.snapshot.application;

import com.example.wowflipper.snapshot.domain.SnapshotExport;
import com.example.wowflipper.snapshot.infrastructure.LuaSavedVariablesParser;
import com.example.wowflipper.snapshot.infrastructure.persistence.MarketSnapshotJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemJpaRepository;
import com.example.wowflipper.shared.ApplicationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

@Service
@Slf4j
public class SnapshotImportService {
    private final String configuredPath;
    private final LuaSavedVariablesParser parser;
    private final SnapshotExportMapper exportMapper;
    private final SnapshotValidation validation;
    private final SnapshotFingerprint fingerprint;
    private final SnapshotImportWriter writer;
    private final MarketSnapshotJpaRepository snapshots;
    private final SnapshotSyncMonitor monitor;
    private final SnapshotPriceAnomalyDetector anomalyDetector;
    private final SnapshotItemJpaRepository snapshotItems;

    public SnapshotImportService(
            @Value("${wowflipper.export.path:}") String configuredPath,
            LuaSavedVariablesParser parser,
            SnapshotExportMapper exportMapper,
            SnapshotValidation validation,
            SnapshotFingerprint fingerprint,
            SnapshotImportWriter writer,
            MarketSnapshotJpaRepository snapshots,
            SnapshotSyncMonitor monitor,
            SnapshotPriceAnomalyDetector anomalyDetector,
            SnapshotItemJpaRepository snapshotItems
    ) {
        this.configuredPath = configuredPath;
        this.parser = parser;
        this.exportMapper = exportMapper;
        this.validation = validation;
        this.fingerprint = fingerprint;
        this.writer = writer;
        this.snapshots = snapshots;
        this.monitor = monitor;
        this.anomalyDetector = anomalyDetector;
        this.snapshotItems = snapshotItems;
    }

    private static String formatMiB(long bytes) {
        return String.format(java.util.Locale.ROOT, "%.2f", bytes / (1024.0 * 1024.0));
    }

    private static long elapsedMillis(long startedAt) {
        return (System.nanoTime() - startedAt) / 1_000_000;
    }

    public SyncResult syncLatest() {
        if (!monitor.start()) {
            throw new ApplicationException(ApplicationException.Code.CONFLICT,
                    "A snapshot synchronization is already running");
        }
        long startedAt = System.nanoTime();
        try {
            if (configuredPath == null || configuredPath.isBlank()) {
                throw new ApplicationException(ApplicationException.Code.SERVICE_UNAVAILABLE,
                        "Set WOWFLIPPER_EXPORT_PATH to the WoWFlipper SavedVariables file");
            }
            Path path = Path.of(configuredPath).toAbsolutePath().normalize();
            if (!Files.isRegularFile(path)) {
                throw new ApplicationException(ApplicationException.Code.CONFLICT,
                        "No saved WoWFlipper export was found. Run a full Auctionator scan and reload or exit WoW first.");
            }

            long fileSize = Files.size(path);
            if (fileSize > 64L * 1024 * 1024) {
                throw new IllegalArgumentException("SavedVariables file exceeds 64 MiB");
            }
            update("reading", "Reading SavedVariables file (" + formatMiB(fileSize) + " MiB)", 2, 0, fileSize);
            log.info("Snapshot sync started: exportSizeBytes={}", fileSize);
            byte[] bytes = Files.readAllBytes(path);
            String source = new String(bytes, StandardCharsets.UTF_8);

            update("parsing", "Reading Lua export", 8, 0, 0);
            long phaseStartedAt = System.nanoTime();
            Map<Object, Object> luaTable = parser.parseExport(source);
            log.info("Snapshot sync parsed Lua export in {} ms", elapsedMillis(phaseStartedAt));

            update("mapping", "Mapping items and price history", 38, 0, 0);
            phaseStartedAt = System.nanoTime();
            SnapshotExport export = exportMapper.fromLuaTable(luaTable);
            log.info("Snapshot sync mapped items={} dailyPrices={} in {} ms",
                    export.items().size(), export.dailyPrices().size(), elapsedMillis(phaseStartedAt));

            update("validation", "Validating snapshot data", 55, 0, 0);
            validation.validate(export);

            update("fingerprint", "Calculating snapshot fingerprint", 60, 0, 0);
            phaseStartedAt = System.nanoTime();
            String hash = fingerprint.sha256(export);
            log.info("Snapshot sync fingerprinted snapshotId={} in {} ms", export.snapshotId(), elapsedMillis(phaseStartedAt));

            update("price-check", "Comparing prices against recent market history", 62, 0, export.items().size());
            phaseStartedAt = System.nanoTime();
            SnapshotPriceAnomalyDetector.Analysis analysis = anomalyDetector.analyze(export);
            monitor.setPriceAnomalyCount(analysis.flaggedItemCount());
            log.info("Snapshot price check completed: flaggedItems={} suspiciousBuyouts={} suspiciousBids={} excludedHistoryPoints={} elapsedMs={}",
                    analysis.flaggedItemCount(), analysis.anomalousBuyoutCount(), analysis.anomalousBidCount(),
                    analysis.excludedHistoryPointCount(), elapsedMillis(phaseStartedAt));

            update("database", "Saving snapshot to PostgreSQL", 65, 0, export.items().size());
            SnapshotImportWriter.ImportResult result = writer.save(analysis.export(), hash,
                    analysis.excludedHistoryPoints(), monitor);
            monitor.complete(result.imported() ? "Synchronization complete" : "Snapshot is already up to date");
            log.info("Snapshot sync finished: status={} snapshotId={} itemCount={} elapsedMs={}",
                    result.imported() ? "imported" : "unchanged", export.snapshotId(), result.itemCount(), elapsedMillis(startedAt));
            return new SyncResult(result.imported() ? "imported" : "unchanged", export.snapshotId(),
                    export.realm(), export.gameBuild(), export.completedAt(), result.itemCount());
        } catch (ApplicationException exception) {
            monitor.fail(exception.getMessage());
            log.warn("Snapshot sync failed: code={} message={}", exception.getCode(), exception.getMessage());
            throw exception;
        } catch (IllegalArgumentException exception) {
            ApplicationException invalidExport = new ApplicationException(
                    ApplicationException.Code.INVALID_DATA,
                    "The WoWFlipper SavedVariables export is invalid: " + exception.getMessage(), exception);
            monitor.fail(invalidExport.getMessage());
            log.warn("Snapshot sync rejected: {}", exception.getMessage());
            throw invalidExport;
        } catch (IOException exception) {
            ApplicationException readFailure = new ApplicationException(
                    ApplicationException.Code.INTERNAL_ERROR,
                    "Could not read the WoWFlipper SavedVariables file", exception);
            monitor.fail(readFailure.getMessage());
            log.error("Snapshot sync could not read SavedVariables", exception);
            throw readFailure;
        } catch (RuntimeException exception) {
            monitor.fail("Synchronization failed: " + exception.getMessage());
            log.error("Snapshot sync failed", exception);
            throw new ApplicationException(ApplicationException.Code.INTERNAL_ERROR,
                    "Snapshot synchronization failed", exception);
        }
    }

    private void update(String phase, String message, int percent, long processed, long total) {
        monitor.update(phase, message, percent, processed, total);
        log.info("Snapshot sync phase: {} ({}%)", phase, percent);
    }

    public java.util.Optional<SnapshotSummary> latestSnapshot() {
        return snapshots.findLatestSnapshot().map(snapshot -> {
            var anomalies = snapshotItems.findPriceAnomalies(snapshot.getSnapshotId(), 20).stream()
                    .map(row -> new PriceAnomaly(row.getItemKey(), row.getItemId(), row.getName(),
                            row.getBidAnomalyType(), row.getBidPriceCopper(),
                            row.getPriceAnomalyType(), row.getBuyoutPriceCopper(),
                            row.getAnomalyReferencePriceCopper(), row.getAnomalyHistoryDays(),
                            row.getAnomalyLowThresholdCopper(), row.getAnomalyHighThresholdCopper(), row.getHistoryAnomalyType(),
                            row.getExcludedHistoryPointCount(), row.getHistoryAnomalyPriceCopper(),
                            row.getHistoryAnomalyDay()))
                    .toList();
            long insufficientHistoryCount = snapshotItems.countItemsWithInsufficientHistory(
                    snapshot.getSnapshotId(), anomalyDetector.minimumHistoryDays());
            return new SnapshotSummary(snapshot.getSnapshotId(), snapshot.getRealm(), snapshot.getGameBuild(),
                    snapshot.getCompletedAt(), snapshot.getItemCount(), snapshot.getImportedAt(), snapshot.getScanType(),
                    snapshotItems.countPriceAnomalies(snapshot.getSnapshotId()), insufficientHistoryCount, anomalies);
        });
    }

    public record SyncResult(
            String status,
            String snapshotId,
            String realm,
            String gameBuild,
            java.time.Instant completedAt,
            int itemCount
    ) {
    }

    public record SnapshotSummary(String snapshotId, String realm, String gameBuild,
                                  java.time.Instant completedAt, int itemCount, java.time.Instant importedAt,
                                  String scanType, long priceAnomalyCount, long insufficientHistoryItemCount,
                                  java.util.List<PriceAnomaly> priceAnomalies) {
    }

    public record PriceAnomaly(String itemKey, int itemId, String name, String bidAnomalyType,
                               Long bidPriceCopper, String priceAnomalyType,
                               Long buyoutPriceCopper, Long referencePriceCopper,
                               int historyDays, Long lowThresholdCopper, Long highThresholdCopper,
                               String historyAnomalyType, int excludedHistoryPointCount,
                               Long historyAnomalyPriceCopper, java.time.LocalDate historyAnomalyDay) {
    }
}
