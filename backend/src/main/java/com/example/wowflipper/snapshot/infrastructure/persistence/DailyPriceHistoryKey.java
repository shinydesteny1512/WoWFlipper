package com.example.wowflipper.snapshot.infrastructure.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.Objects;

@Embeddable
public class DailyPriceHistoryKey implements Serializable {
    @Column(name = "realm_id")
    private Long realmId;
    @Column(name = "item_key", length = 200)
    private String itemKey;
    @Column(name = "price_day")
    private LocalDate priceDay;

    protected DailyPriceHistoryKey() {
    }

    public DailyPriceHistoryKey(Long realmId, String itemKey, LocalDate priceDay) {
        this.realmId = realmId;
        this.itemKey = itemKey;
        this.priceDay = priceDay;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof DailyPriceHistoryKey that)) return false;
        return Objects.equals(realmId, that.realmId) && Objects.equals(itemKey, that.itemKey)
                && Objects.equals(priceDay, that.priceDay);
    }

    @Override
    public int hashCode() {
        return Objects.hash(realmId, itemKey, priceDay);
    }
}
