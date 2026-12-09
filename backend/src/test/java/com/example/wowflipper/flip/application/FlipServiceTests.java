package com.example.wowflipper.flip.application;

import com.example.wowflipper.flip.domain.FlipCandidate;
import com.example.wowflipper.flip.domain.FlipCriteria;
import com.example.wowflipper.flip.infrastructure.FlipJpaRepository;
import com.example.wowflipper.flip.infrastructure.FlipPageRow;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FlipServiceTests {
    private final FlipJpaRepository repository = mock(FlipJpaRepository.class);
    private final FlipService service = new FlipService(repository, 0.05, 0.10, Duration.ofHours(24));

    @Test
    void returnsRequestedDatabasePageAndAggregates() {
        // given
        FlipPageRow row = flipRow("item-26", 30, 45_000);
        when(repository.findLatestFlipPage(eq(new BigDecimal("0.95")), eq(new BigDecimal("0.1")),
                any(Instant.class), eq(false), eq(25), eq(25L))).thenReturn(List.of(row));

        // when
        FlipService.FlipPage result = service.findFlips(1, 25, false);

        // then
        assertEquals(List.of("item-26"), result.items().stream().map(FlipCandidate::itemKey).toList());
        assertEquals(1, result.page());
        assertEquals(25, result.size());
        assertEquals(30, result.total());
        assertEquals(2, result.totalPages());
        assertEquals(45_000, result.totalExpectedProfitCopper());
        assertFalse(result.includeRisky());
        verify(repository).findLatestFlipPage(eq(new BigDecimal("0.95")), eq(new BigDecimal("0.1")),
                any(Instant.class), eq(false), eq(25), eq(25L));
    }

    @Test
    void carriesRiskFilterIntoDatabaseQuery() {
        // given
        FlipPageRow risky = flipRow("risky", 1, 8_000);
        when(repository.findLatestFlipPage(eq(new BigDecimal("0.95")), eq(new BigDecimal("0.1")),
                any(Instant.class), eq(true), eq(50), eq(0L))).thenReturn(List.of(risky));

        // when
        FlipService.FlipPage result = service.findFlips(0, 50, true);

        // then
        assertTrue(result.includeRisky());
        assertEquals("risky", result.items().getFirst().itemKey());
    }

    @Test
    void getsTotalsFromFirstPageWhenRequestedPageIsPastEnd() {
        // given
        FlipPageRow firstPageRow = flipRow("last-existing", 26, 19_500);
        when(repository.findLatestFlipPage(eq(new BigDecimal("0.95")), eq(new BigDecimal("0.1")),
                any(Instant.class), eq(false), eq(25), eq(50L))).thenReturn(List.of());
        when(repository.findLatestFlipPage(eq(new BigDecimal("0.95")), eq(new BigDecimal("0.1")),
                any(Instant.class), eq(false), eq(1), eq(0L))).thenReturn(List.of(firstPageRow));

        // when
        FlipService.FlipPage result = service.findFlips(2, 25, false);

        // then
        assertEquals(List.of(), result.items());
        assertEquals(26, result.total());
        assertEquals(2, result.totalPages());
        assertEquals(19_500, result.totalExpectedProfitCopper());
    }

    @Test
    void rejectsUnsupportedPaginationValues() {
        // given
        int invalidPage = -1;

        // when / then
        assertThrows(IllegalArgumentException.class, () -> service.findFlips(invalidPage, 25, false));
        assertThrows(IllegalArgumentException.class, () -> service.findFlips(0, 20, false));
    }

    @Test
    void returnsConfiguredFlipCriteria() {
        // given
        Duration staleAfter = Duration.ofHours(24);

        // when
        FlipCriteria criteria = service.criteria();

        // then
        assertEquals(0.05, criteria.auctionHouseCut());
        assertEquals(0.10, criteria.minimumRoi());
        assertEquals(staleAfter, criteria.staleAfter());
    }

    private FlipPageRow flipRow(String itemKey, long total, long totalExpectedProfitCopper) {
        FlipPageRow row = mock(FlipPageRow.class);
        when(row.getItemKey()).thenReturn(itemKey);
        when(row.getItemId()).thenReturn(100);
        when(row.getName()).thenReturn("Test Item");
        when(row.getClassId()).thenReturn(7);
        when(row.getClassName()).thenReturn("Trade Goods");
        when(row.getSubclassId()).thenReturn(7);
        when(row.getSubclassName()).thenReturn("Metal & Stone");
        when(row.getQuality()).thenReturn(1);
        when(row.getAvailableQuantity()).thenReturn(10L);
        when(row.getCurrentPriceCopper()).thenReturn(8_000L);
        when(row.getReferencePriceCopper()).thenReturn(10_000L);
        when(row.getNetSellPriceCopper()).thenReturn(9_500L);
        when(row.getExpectedProfitCopper()).thenReturn(1_500L);
        when(row.getRoi()).thenReturn(new BigDecimal("0.1875"));
        when(row.getHistoryDays()).thenReturn(7L);
        when(row.getScannedAt()).thenReturn(Instant.parse("2026-12-09T10:00:00Z"));
        when(row.getRecommended()).thenReturn(true);
        when(row.getStale()).thenReturn(false);
        when(row.getTotal()).thenReturn(total);
        when(row.getTotalExpectedProfitCopper()).thenReturn(totalExpectedProfitCopper);
        return row;
    }
}
