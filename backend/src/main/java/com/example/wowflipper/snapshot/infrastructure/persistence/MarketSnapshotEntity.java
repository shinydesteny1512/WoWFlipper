package com.example.wowflipper.snapshot.infrastructure.persistence;

import jakarta.persistence.*;
import lombok.Getter;

import java.time.Instant;

@Getter
@Entity
@Table(name = "market_snapshot")
public class MarketSnapshotEntity {
    @Id
    @Column(name = "snapshot_id", length = 160)
    private String snapshotId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "realm_id", nullable = false)
    private GameRealmEntity realm;

    @Column(name = "completed_at", nullable = false)
    private Instant completedAt;

    @Column(name = "scan_type", nullable = false, length = 24)
    private String scanType;

    @Column(name = "schema_version", nullable = false)
    private int schemaVersion;

    @Column(name = "item_count", nullable = false)
    private int itemCount;

    @Column(name = "payload_sha256", nullable = false, length = 64)
    private String payloadSha256;

    @Column(name = "imported_at", nullable = false)
    private Instant importedAt;

    protected MarketSnapshotEntity() {
    }

    public MarketSnapshotEntity(String snapshotId, GameRealmEntity realm, Instant completedAt,
                                String scanType, int schemaVersion, int itemCount, String payloadSha256, Instant importedAt) {
        this.snapshotId = snapshotId;
        this.realm = realm;
        this.completedAt = completedAt;
        this.scanType = scanType;
        this.schemaVersion = schemaVersion;
        this.itemCount = itemCount;
        this.payloadSha256 = payloadSha256;
        this.importedAt = importedAt;
    }

}
