package com.example.wowflipper.snapshot.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import com.example.wowflipper.shared.ApplicationException;
import com.example.wowflipper.snapshot.infrastructure.LuaSavedVariablesParser;
import com.example.wowflipper.snapshot.infrastructure.persistence.MarketSnapshotJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.DailyPriceHistoryJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.GameRealmJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotItemJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.CraftingRecipeJpaRepository;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SnapshotImportServiceTests {
  private final LuaSavedVariablesParser parser = new LuaSavedVariablesParser();
  private final SnapshotExportMapper mapper = new SnapshotExportMapper();
  private final SnapshotValidation validation = new SnapshotValidation();
  private final SnapshotFingerprint fingerprint = new SnapshotFingerprint();
  private final SnapshotImportWriter writer = new SnapshotImportWriter(
      mock(GameRealmJpaRepository.class), mock(MarketSnapshotJpaRepository.class),
      mock(SnapshotItemJpaRepository.class),
      mock(com.example.wowflipper.snapshot.infrastructure.persistence.SnapshotBuyoutPriceLevelBatchOperations.class),
      mock(DailyPriceHistoryJpaRepository.class),
      mock(CraftingRecipeJpaRepository.class));
  private final MarketSnapshotJpaRepository snapshots = mock(MarketSnapshotJpaRepository.class);
  private final GameRealmJpaRepository realms = mock(GameRealmJpaRepository.class);
  private final DailyPriceHistoryJpaRepository history = mock(DailyPriceHistoryJpaRepository.class);
  private final SnapshotItemJpaRepository snapshotItems = mock(SnapshotItemJpaRepository.class);

  @Test
  void reportsMissingExportPathAsUnavailable() {
    // given
    SnapshotSyncMonitor monitor = new SnapshotSyncMonitor();
    SnapshotImportService service = service("", monitor);

    // when
    ApplicationException exception = assertThrows(ApplicationException.class, service::syncLatest);

    // then
    assertEquals(ApplicationException.Code.SERVICE_UNAVAILABLE, exception.getCode());
    assertEquals("failed", monitor.current().state());
  }

  @Test
  void reportsMissingSavedExportAsConflict(@TempDir Path tempDirectory) {
    // given
    SnapshotSyncMonitor monitor = new SnapshotSyncMonitor();
    SnapshotImportService service = service(tempDirectory.resolve("missing.lua").toString(), monitor);

    // when
    ApplicationException exception = assertThrows(ApplicationException.class, service::syncLatest);

    // then
    assertEquals(ApplicationException.Code.CONFLICT, exception.getCode());
    assertEquals("failed", monitor.current().state());
  }

  private SnapshotImportService service(String exportPath, SnapshotSyncMonitor monitor) {
    return new SnapshotImportService(exportPath, parser, mapper, validation, fingerprint, writer, snapshots, monitor,
        new SnapshotPriceAnomalyDetector(realms, history, new java.math.BigDecimal("0.5"),
            new java.math.BigDecimal("3.0")), snapshotItems);
  }
}
