package com.example.wowflipper.snapshot.infrastructure.persistence;

import lombok.NoArgsConstructor;
import lombok.RequiredArgsConstructor;

import java.io.Serializable;
import java.util.Objects;

@NoArgsConstructor
@RequiredArgsConstructor
public class SnapshotItemId implements Serializable {
    private String snapshot;
    private String itemKey;

    public SnapshotItemId(String snapshot, String itemKey) {
        this.snapshot = snapshot;
        this.itemKey = itemKey;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) return true;
        if (!(other instanceof SnapshotItemId that)) return false;
        return Objects.equals(snapshot, that.snapshot) && Objects.equals(itemKey, that.itemKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(snapshot, itemKey);
    }
}
