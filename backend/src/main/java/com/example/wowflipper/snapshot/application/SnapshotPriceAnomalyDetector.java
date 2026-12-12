package com.example.wowflipper.snapshot.application;

import com.example.wowflipper.snapshot.domain.SnapshotExport;
import com.example.wowflipper.snapshot.domain.SnapshotExport.DailyPrice;
import com.example.wowflipper.snapshot.domain.SnapshotExport.SnapshotItem;
import com.example.wowflipper.snapshot.infrastructure.persistence.DailyPriceHistoryJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.GameRealmJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.PriceBaselineProjection;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

@Component
public class SnapshotPriceAnomalyDetector {
    private static final int BASELINE_QUERY_BATCH_SIZE = 5_000;
    private static final int MINIMUM_HISTORY_DAYS = 3;
    private final GameRealmJpaRepository realms;
    private final DailyPriceHistoryJpaRepository history;
    private final BigDecimal lowPriceFactor;
    private final BigDecimal highPriceFactor;

    public SnapshotPriceAnomalyDetector(GameRealmJpaRepository realms, DailyPriceHistoryJpaRepository history,
                                        @Value("${wowflipper.snapshot.anomalies.low-price-factor:0.5}") BigDecimal lowPriceFactor,
                                        @Value("${wowflipper.snapshot.anomalies.high-price-factor:3.0}") BigDecimal highPriceFactor) {
        if (lowPriceFactor.signum() <= 0 || lowPriceFactor.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("Anomaly low-price factor must be greater than zero and less than one");
        }
        if (highPriceFactor.compareTo(BigDecimal.ONE) <= 0) {
            throw new IllegalArgumentException("Anomaly high-price factor must be greater than one");
        }
        this.realms = realms;
        this.history = history;
        this.lowPriceFactor = lowPriceFactor;
        this.highPriceFactor = highPriceFactor;
    }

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
                Long median = row.getMedianPriceCopper() == null ? null : row.getMedianPriceCopper()
                        .setScale(0, RoundingMode.HALF_UP).longValueExact();
                baselines.put(row.getItemKey(), new Baseline(median, Math.toIntExact(row.getHistoryDays())));
            }
        }

        Map<String, HistoryAnomaly> historyAnomalies = new HashMap<>();
        List<DailyPrice> acceptedHistory = new ArrayList<>(export.dailyPrices().size());
        List<DailyPrice> excludedHistoryPoints = new ArrayList<>();
        for (DailyPrice price : export.dailyPrices()) {
            Baseline baseline = baselines.get(price.itemKey());
            String anomalyType = baseline == null || !baseline.hasEnoughHistory(MINIMUM_HISTORY_DAYS)
                    || !price.day().isBefore(scanDay)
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
            String buyoutAnomaly = baseline == null || !baseline.hasEnoughHistory(MINIMUM_HISTORY_DAYS)
                    || item.buyoutPriceCopper() == null
                    ? null : anomalyType(item.buyoutPriceCopper(), baseline.medianPriceCopper());
            String bidAnomaly = baseline == null || !baseline.hasEnoughHistory(MINIMUM_HISTORY_DAYS)
                    || item.bidPriceCopper() == null
                    || BigDecimal.valueOf(item.bidPriceCopper()).compareTo(
                            BigDecimal.valueOf(baseline.medianPriceCopper()).multiply(highPriceFactor)) <= 0
                    ? null : "HIGH_PRICE";
            if (buyoutAnomaly != null) anomalousBuyouts++;
            if (bidAnomaly != null) anomalousBids++;
            HistoryAnomaly historyAnomaly = historyAnomalies.get(item.itemKey());
            if (buyoutAnomaly != null || bidAnomaly != null || historyAnomaly != null) flaggedItems++;
            analyzedItems.add(item.withPriceAnomalies(buyoutAnomaly,
                    bidAnomaly,
                    buyoutAnomaly != null || bidAnomaly != null || historyAnomaly != null
                            ? Objects.requireNonNull(baseline).medianPriceCopper() : null,
                    baseline == null ? 0 : baseline.historyDays(),
                    baseline == null || baseline.medianPriceCopper() == null ? null : threshold(baseline.medianPriceCopper(), lowPriceFactor),
                    baseline == null || baseline.medianPriceCopper() == null ? null : threshold(baseline.medianPriceCopper(), highPriceFactor),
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
        if (price.compareTo(median.multiply(lowPriceFactor)) < 0) return "LOW_PRICE";
        if (price.compareTo(median.multiply(highPriceFactor)) > 0) return "HIGH_PRICE";
        return null;
    }

    private long threshold(long medianPriceCopper, BigDecimal factor) {
        return BigDecimal.valueOf(medianPriceCopper).multiply(factor)
                .setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    public int minimumHistoryDays() {
        return MINIMUM_HISTORY_DAYS;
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

    private record Baseline(Long medianPriceCopper, int historyDays) {
        private boolean hasEnoughHistory(int minimumDays) {
            return medianPriceCopper != null && historyDays >= minimumDays;
        }
    }

    private record HistoryAnomaly(String type, int count, long priceCopper, LocalDate day) {
    }
}
