package com.example.wowflipper.snapshot.application;

import com.example.wowflipper.snapshot.domain.SnapshotExport;
import com.example.wowflipper.snapshot.domain.SnapshotExport.DailyPrice;
import com.example.wowflipper.snapshot.domain.SnapshotExport.SnapshotItem;
import com.example.wowflipper.snapshot.infrastructure.persistence.DailyPriceHistoryJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.GameRealmJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.PriceBaselineProjection;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

@Component
@RequiredArgsConstructor
public class SnapshotPriceAnomalyDetector {
    private static final int MINIMUM_BASELINE_DAYS = 3;
    private static final int BASELINE_QUERY_BATCH_SIZE = 5_000;
    private static final BigDecimal LOW_PRICE_FACTOR = new BigDecimal("0.5");
    private static final BigDecimal HIGH_PRICE_FACTOR = new BigDecimal("3.0");
    private final GameRealmJpaRepository realms;
    private final DailyPriceHistoryJpaRepository history;

    public Analysis analyze(SnapshotExport export) {
        LocalDate scanDay = export.completedAt().atZone(ZoneOffset.UTC).toLocalDate();
        var realm = realms.findByRealmKeyAndGameBuild(export.realm(), export.gameBuild()).orElse(null);
        if (realm == null || export.items().isEmpty()) {
            return new Analysis(export, List.of(), 0, 0, 0);
        }

        List<String> itemKeys = export.items().stream().map(SnapshotItem::itemKey).distinct().toList();
        Map<String, Baseline> baselines = new HashMap<>();
        for (int batchStart = 0; batchStart < itemKeys.size(); batchStart += BASELINE_QUERY_BATCH_SIZE) {
            int batchEnd = Math.min(batchStart + BASELINE_QUERY_BATCH_SIZE, itemKeys.size());
            for (PriceBaselineProjection row : history.findMedianPriceBaselines(realm.getId(),
                    itemKeys.subList(batchStart, batchEnd), scanDay.minusDays(7), scanDay)) {
                if (row.getHistoryDays() >= MINIMUM_BASELINE_DAYS && row.getMedianPriceCopper() != null) {
                    baselines.put(row.getItemKey(), new Baseline(row.getMedianPriceCopper()
                            .setScale(0, RoundingMode.HALF_UP).longValueExact()));
                }
            }
        }
        if (baselines.isEmpty()) {
            return new Analysis(export, List.of(), 0, 0, 0);
        }

        Map<String, HistoryAnomaly> historyAnomalies = new HashMap<>();
        List<DailyPrice> acceptedHistory = new ArrayList<>(export.dailyPrices().size());
        List<DailyPrice> excludedHistoryPoints = new ArrayList<>();
        for (DailyPrice price : export.dailyPrices()) {
            Baseline baseline = baselines.get(price.itemKey());
            String anomalyType = baseline == null || !price.day().isBefore(scanDay)
                    ? null : anomalyType(price.minPriceCopper(), baseline.medianPriceCopper());
            if (anomalyType == null) {
                acceptedHistory.add(price);
                continue;
            }
            excludedHistoryPoints.add(price);
            HistoryAnomaly previous = historyAnomalies.get(price.itemKey());
            boolean preferCurrent = previous == null
                    || ("LOW_PRICE".equals(anomalyType) && !"LOW_PRICE".equals(previous.type()))
                    || (anomalyType.equals(previous.type()) && isMoreExtreme(price.minPriceCopper(), previous.priceCopper(), anomalyType));
            historyAnomalies.put(price.itemKey(), new HistoryAnomaly(
                    preferCurrent ? anomalyType : previous.type(),
                    previous == null ? 1 : previous.count() + 1,
                    preferCurrent ? price.minPriceCopper() : previous.priceCopper(),
                    preferCurrent ? price.day() : previous.day()));
        }

        int anomalousBuyouts = 0;
        int anomalousBids = 0;
        int flaggedItems = 0;
        List<SnapshotItem> analyzedItems = new ArrayList<>(export.items().size());
        for (SnapshotItem item : export.items()) {
            Baseline baseline = baselines.get(item.itemKey());
            String buyoutAnomaly = baseline == null || item.buyoutPriceCopper() == null
                    ? null : anomalyType(item.buyoutPriceCopper(), baseline.medianPriceCopper());
            String bidAnomaly = baseline == null || item.bidPriceCopper() == null
                    || BigDecimal.valueOf(item.bidPriceCopper()).compareTo(
                            BigDecimal.valueOf(baseline.medianPriceCopper()).multiply(HIGH_PRICE_FACTOR)) <= 0
                    ? null : "HIGH_PRICE";
            if (buyoutAnomaly != null) anomalousBuyouts++;
            if (bidAnomaly != null) anomalousBids++;
            HistoryAnomaly historyAnomaly = historyAnomalies.get(item.itemKey());
            if (buyoutAnomaly != null || bidAnomaly != null || historyAnomaly != null) flaggedItems++;
            analyzedItems.add(item.withPriceAnomalies(buyoutAnomaly,
                    bidAnomaly,
                    buyoutAnomaly != null || bidAnomaly != null || historyAnomaly != null
                            ? Objects.requireNonNull(baseline).medianPriceCopper() : null,
                    historyAnomaly == null ? null : historyAnomaly.type(),
                    historyAnomaly == null ? 0 : historyAnomaly.count(),
                    historyAnomaly == null ? null : historyAnomaly.priceCopper(),
                    historyAnomaly == null ? null : historyAnomaly.day()));
        }

        SnapshotExport analyzedExport = new SnapshotExport(export.schemaVersion(), export.snapshotId(), export.realm(),
                export.gameBuild(), export.completedAt(), export.scanType(), analyzedItems, acceptedHistory,
                export.professions());
        return new Analysis(analyzedExport, excludedHistoryPoints, anomalousBuyouts, anomalousBids, flaggedItems);
    }

    private String anomalyType(long priceCopper, long medianCopper) {
        BigDecimal price = BigDecimal.valueOf(priceCopper);
        BigDecimal median = BigDecimal.valueOf(medianCopper);
        if (price.compareTo(median.multiply(LOW_PRICE_FACTOR)) < 0) return "LOW_PRICE";
        if (price.compareTo(median.multiply(HIGH_PRICE_FACTOR)) > 0) return "HIGH_PRICE";
        return null;
    }

    private boolean isMoreExtreme(long currentPrice, long previousPrice, String type) {
        return "LOW_PRICE".equals(type) ? currentPrice < previousPrice : currentPrice > previousPrice;
    }

    public record Analysis(SnapshotExport export, List<DailyPrice> excludedHistoryPoints,
                           int anomalousBuyoutCount, int anomalousBidCount, int flaggedItemCount) {
        public Analysis {
            excludedHistoryPoints = List.copyOf(excludedHistoryPoints);
        }

        public int excludedHistoryPointCount() {
            return excludedHistoryPoints.size();
        }
    }

    private record Baseline(long medianPriceCopper) {
    }

    private record HistoryAnomaly(String type, int count, long priceCopper, LocalDate day) {
    }
}
