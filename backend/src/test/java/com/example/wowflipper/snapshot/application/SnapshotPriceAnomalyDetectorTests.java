package com.example.wowflipper.snapshot.application;

import com.example.wowflipper.snapshot.domain.SnapshotExport;
import com.example.wowflipper.snapshot.infrastructure.persistence.DailyPriceHistoryJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.GameRealmEntity;
import com.example.wowflipper.snapshot.infrastructure.persistence.GameRealmJpaRepository;
import com.example.wowflipper.snapshot.infrastructure.persistence.PriceBaselineProjection;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class SnapshotPriceAnomalyDetectorTests {
    private final GameRealmJpaRepository realms = mock(GameRealmJpaRepository.class);
    private final DailyPriceHistoryJpaRepository history = mock(DailyPriceHistoryJpaRepository.class);

    @Test
    void preservesProfessionRecipesWhileAnalyzingSnapshotPrices() {
        // given
        var completedAt = Instant.parse("2026-12-09T12:00:00Z");
        var item = new SnapshotExport.SnapshotItem("ore", 2770, "Copper Ore", 7, "Trade Goods",
                0, "Miscellaneous", 1, 100L, 10L);
        var recipe = new SnapshotExport.CraftingRecipe("1001", "Copper Bar", 2840, 1,
                true, List.of(new SnapshotExport.CraftingReagent(2770, 1)));
        var profession = new SnapshotExport.CraftingProfession(164, "Blacksmithing", List.of(recipe));
        var export = new SnapshotExport(1, "Realm:build:scan", "Realm", "build", completedAt,
                "full", List.of(item), List.of(), List.of(profession));
        var realm = mock(GameRealmEntity.class);
        when(realm.getId()).thenReturn(1L);
        when(realms.findByRealmKeyAndGameBuild("Realm", "build")).thenReturn(Optional.of(realm));
        var baseline = mock(PriceBaselineProjection.class);
        when(baseline.getItemKey()).thenReturn("ore");
        when(baseline.getHistoryDays()).thenReturn(3L);
        when(baseline.getMedianPriceCopper()).thenReturn(BigDecimal.valueOf(100));
        when(history.findMedianPriceBaselines(1L, List.of("ore"),
                completedAt.atZone(java.time.ZoneOffset.UTC).toLocalDate().minusDays(7),
                completedAt.atZone(java.time.ZoneOffset.UTC).toLocalDate())).thenReturn(List.of(baseline));
        var detector = detector();

        // when
        var result = detector.analyze(export);

        // then
        assertEquals(List.of(profession), result.export().professions());
    }

    @Test
    void reportsConfiguredLimitsAndHistoryEvidenceForFlaggedBuyout() {
        // given
        var completedAt = Instant.parse("2026-12-09T12:00:00Z");
        var item = new SnapshotExport.SnapshotItem("ore", 2770, "Copper Ore", 7, "Trade Goods",
                0, "Miscellaneous", 1, null, 100L, 10L, 49L, 20L);
        var export = new SnapshotExport(1, "Realm:build:scan", "Realm", "build", completedAt,
                "full", List.of(item), List.of());
        givenRealmAndBaseline(completedAt, 3);

        // when
        var result = detector(new BigDecimal("0.6"), new BigDecimal("2.0")).analyze(export);
        var analyzedItem = result.export().items().getFirst();

        // then
        assertEquals("LOW_PRICE", analyzedItem.priceAnomalyType());
        assertEquals(100L, analyzedItem.anomalyReferencePriceCopper());
        assertEquals(3, analyzedItem.anomalyHistoryDays());
        assertEquals(60L, analyzedItem.anomalyLowThresholdCopper());
        assertEquals(200L, analyzedItem.anomalyHighThresholdCopper());
    }

    @Test
    void keepsLowHistoryEvidenceButDoesNotClassifyItAsNormalOrAnomalous() {
        // given
        var completedAt = Instant.parse("2026-12-09T12:00:00Z");
        var item = new SnapshotExport.SnapshotItem("ore", 2770, "Copper Ore", 7, "Trade Goods",
                0, "Miscellaneous", 1, null, 100L, 10L, 1L, 1L);
        var export = new SnapshotExport(1, "Realm:build:scan", "Realm", "build", completedAt,
                "full", List.of(item), List.of());
        givenRealmAndBaseline(completedAt, 2);

        // when
        var result = detector().analyze(export);
        var analyzedItem = result.export().items().getFirst();

        // then
        assertNull(analyzedItem.priceAnomalyType());
        assertNull(analyzedItem.bidAnomalyType());
        assertEquals(2, analyzedItem.anomalyHistoryDays());
        assertEquals(0, result.flaggedItemCount());
    }

    private void givenRealmAndBaseline(Instant completedAt, long historyDays) {
        var realm = mock(GameRealmEntity.class);
        when(realm.getId()).thenReturn(1L);
        when(realms.findByRealmKeyAndGameBuild("Realm", "build")).thenReturn(Optional.of(realm));
        var baseline = mock(PriceBaselineProjection.class);
        when(baseline.getItemKey()).thenReturn("ore");
        when(baseline.getHistoryDays()).thenReturn(historyDays);
        when(baseline.getMedianPriceCopper()).thenReturn(BigDecimal.valueOf(100));
        when(history.findMedianPriceBaselines(1L, List.of("ore"),
                completedAt.atZone(java.time.ZoneOffset.UTC).toLocalDate().minusDays(7),
                completedAt.atZone(java.time.ZoneOffset.UTC).toLocalDate())).thenReturn(List.of(baseline));
    }

    private SnapshotPriceAnomalyDetector detector() {
        return detector(new BigDecimal("0.5"), new BigDecimal("3.0"));
    }

    private SnapshotPriceAnomalyDetector detector(BigDecimal lowFactor, BigDecimal highFactor) {
        return new SnapshotPriceAnomalyDetector(realms, history, lowFactor, highFactor);
    }
}
