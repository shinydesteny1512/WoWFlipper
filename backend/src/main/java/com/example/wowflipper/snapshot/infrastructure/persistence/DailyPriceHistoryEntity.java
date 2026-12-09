package com.example.wowflipper.snapshot.infrastructure.persistence;

import jakarta.persistence.*;
import lombok.Getter;

@Getter
@Entity
@Table(name = "daily_price_history")
public class DailyPriceHistoryEntity {
    @EmbeddedId
    private DailyPriceHistoryKey id;

    @MapsId("realmId")
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "realm_id", nullable = false)
    private GameRealmEntity realm;

    @Column(name = "min_price_copper", nullable = false)
    private long minPriceCopper;
    @Column(name = "max_price_copper", nullable = false)
    private long maxPriceCopper;
    @Column(name = "available_quantity", nullable = false)
    private long availableQuantity;

    protected DailyPriceHistoryEntity() {
    }

    public DailyPriceHistoryEntity(GameRealmEntity realm, String itemKey, java.time.LocalDate day,
                                   long minPriceCopper, long maxPriceCopper, long availableQuantity) {
        this.id = new DailyPriceHistoryKey(realm.getId(), itemKey, day);
        this.realm = realm;
        this.minPriceCopper = minPriceCopper;
        this.maxPriceCopper = maxPriceCopper;
        this.availableQuantity = availableQuantity;
    }

    public void merge(long min, long max, long quantity) {
        minPriceCopper = Math.min(minPriceCopper, min);
        maxPriceCopper = Math.max(maxPriceCopper, max);
        availableQuantity = Math.max(availableQuantity, quantity);
    }
}
