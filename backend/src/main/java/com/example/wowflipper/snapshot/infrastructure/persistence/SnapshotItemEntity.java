package com.example.wowflipper.snapshot.infrastructure.persistence;

import jakarta.persistence.*;
import lombok.Getter;
import java.time.LocalDate;

@Getter
@Entity
@Table(name = "snapshot_item")
@IdClass(SnapshotItemId.class)
public class SnapshotItemEntity {
    @Id
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "snapshot_id", nullable = false)
    private MarketSnapshotEntity snapshot;

    @Id
    @Column(name = "item_key", length = 200)
    private String itemKey;

    @Column(name = "item_id", nullable = false)
    private int itemId;
    @Column(name = "item_name", nullable = false, length = 300)
    private String itemName;
    @Column(name = "class_id", nullable = false)
    private int classId;
    @Column(name = "class_name", nullable = false, length = 160)
    private String className;
    @Column(name = "subclass_id", nullable = false)
    private int subclassId;
    @Column(name = "subclass_name", nullable = false, length = 160)
    private String subclassName;
    private Integer quality;
    @Column(name = "icon_file_id")
    private Long iconFileId;
    @Column(name = "unit_price_copper", nullable = false)
    private long unitPriceCopper;
    @Column(name = "buyout_price_copper")
    private Long buyoutPriceCopper;
    @Column(name = "bid_price_copper")
    private Long bidPriceCopper;
    @Column(name = "bid_anomaly_type", length = 20)
    private String bidAnomalyType;
    @Column(name = "price_anomaly_type", length = 20)
    private String priceAnomalyType;
    @Column(name = "anomaly_reference_price_copper")
    private Long anomalyReferencePriceCopper;
    @Column(name = "anomaly_history_days", nullable = false)
    private int anomalyHistoryDays;
    @Column(name = "anomaly_low_threshold_copper")
    private Long anomalyLowThresholdCopper;
    @Column(name = "anomaly_high_threshold_copper")
    private Long anomalyHighThresholdCopper;
    @Column(name = "history_anomaly_type", length = 20)
    private String historyAnomalyType;
    @Column(name = "excluded_history_point_count", nullable = false)
    private int excludedHistoryPointCount;
    @Column(name = "history_anomaly_price_copper")
    private Long historyAnomalyPriceCopper;
    @Column(name = "history_anomaly_day")
    private LocalDate historyAnomalyDay;
    @Column(name = "available_quantity", nullable = false)
    private long availableQuantity;

    protected SnapshotItemEntity() {
    }

    public SnapshotItemEntity(MarketSnapshotEntity snapshot, String itemKey, int itemId, String itemName,
                              int classId, String className, int subclassId, String subclassName, Integer quality,
                              Long iconFileId, long unitPriceCopper, long availableQuantity) {
        this(snapshot, itemKey, itemId, itemName, classId, className, subclassId, subclassName,
                quality, iconFileId, unitPriceCopper, availableQuantity, unitPriceCopper,
                null, null, null, null, 0, null, null, null, 0, null, null);
    }

    public SnapshotItemEntity(MarketSnapshotEntity snapshot, String itemKey, int itemId, String itemName,
                              int classId, String className, int subclassId, String subclassName, Integer quality,
                              Long iconFileId, long unitPriceCopper, long availableQuantity,
                              Long buyoutPriceCopper, Long bidPriceCopper) {
        this(snapshot, itemKey, itemId, itemName, classId, className, subclassId, subclassName,
                quality, iconFileId, unitPriceCopper, availableQuantity, buyoutPriceCopper, bidPriceCopper,
                null, null, null, 0, null, null, null, 0, null, null);
    }

    public SnapshotItemEntity(MarketSnapshotEntity snapshot, String itemKey, int itemId, String itemName,
                              int classId, String className, int subclassId, String subclassName, Integer quality,
                              Long iconFileId, long unitPriceCopper, long availableQuantity,
                              Long buyoutPriceCopper, Long bidPriceCopper, String bidAnomalyType, String priceAnomalyType,
                              Long anomalyReferencePriceCopper, int anomalyHistoryDays,
                              Long anomalyLowThresholdCopper, Long anomalyHighThresholdCopper,
                              String historyAnomalyType, int excludedHistoryPointCount,
                              Long historyAnomalyPriceCopper, LocalDate historyAnomalyDay) {
        this.snapshot = snapshot;
        this.itemKey = itemKey;
        this.itemId = itemId;
        this.itemName = itemName;
        this.classId = classId;
        this.className = className;
        this.subclassId = subclassId;
        this.subclassName = subclassName;
        this.quality = quality;
        this.iconFileId = iconFileId;
        this.unitPriceCopper = unitPriceCopper;
        this.buyoutPriceCopper = buyoutPriceCopper;
        this.bidPriceCopper = bidPriceCopper;
        this.bidAnomalyType = bidAnomalyType;
        this.priceAnomalyType = priceAnomalyType;
        this.anomalyReferencePriceCopper = anomalyReferencePriceCopper;
        this.anomalyHistoryDays = anomalyHistoryDays;
        this.anomalyLowThresholdCopper = anomalyLowThresholdCopper;
        this.anomalyHighThresholdCopper = anomalyHighThresholdCopper;
        this.historyAnomalyType = historyAnomalyType;
        this.excludedHistoryPointCount = excludedHistoryPointCount;
        this.historyAnomalyPriceCopper = historyAnomalyPriceCopper;
        this.historyAnomalyDay = historyAnomalyDay;
        this.availableQuantity = availableQuantity;
    }
}
