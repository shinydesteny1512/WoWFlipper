package com.example.wowflipper.snapshot.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.example.wowflipper.shared.ApplicationException;
import com.example.wowflipper.snapshot.domain.SnapshotExport;
import com.example.wowflipper.snapshot.infrastructure.persistence.DailyPriceHistoryJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.GameRealmEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.GameRealmJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.MarketSnapshotEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.MarketSnapshotJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeJpaRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class SnapshotImportWriterTests {
  @Test
  void rejectsReusedSnapshotIdWithDifferentContent() {
    // given
    String snapshotId = "realm:build:scan";
    Instant now = Instant.parse("2026-12-08T12:00:00Z");
    var existingSnapshot = new MarketSnapshotEntity(snapshotId,
        new GameRealmEntity("Test Realm", "16001"), now, "full", 1, 0, "old-hash", now);
    MarketSnapshotJpaRepository snapshots = mock(MarketSnapshotJpaRepository.class);
    when(snapshots.findById(snapshotId)).thenReturn(Optional.of(existingSnapshot));
    var writer = new SnapshotImportWriter(mock(GameRealmJpaRepository.class), snapshots,
        mock(SnapshotItemJpaRepository.class),
        mock(com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotBuyoutPriceLevelBatchOperations.class),
        mock(DailyPriceHistoryJpaRepository.class),
        mock(CraftingRecipeJpaRepository.class));
    var export = new SnapshotExport(1, snapshotId, "Test Realm", "16001", now,
        "full", List.of(), List.of());

    // when
    ApplicationException exception = assertThrows(ApplicationException.class,
        () -> writer.save(export, "new-hash", new SnapshotSyncMonitor()));

    // then
    assertEquals(ApplicationException.Code.CONFLICT, exception.getCode());
  }
}
