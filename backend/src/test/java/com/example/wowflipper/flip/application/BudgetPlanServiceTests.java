package com.example.wowflipper.flip.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.wowflipper.flip.infrastructure.BudgetPlanCandidateRow;
import com.example.wowflipper.flip.infrastructure.BudgetPlanJpaRepository;
import com.example.wowflipper.flip.infrastructure.BudgetPlanSnapshotRow;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BudgetPlanServiceTests {
    private final BudgetPlanJpaRepository repository = mock(BudgetPlanJpaRepository.class);
    private final BudgetPlanService service = new BudgetPlanService(repository, 0.05, 0.10, Duration.ofHours(24));

    @Test
    void rejectsNonPositiveBudgets() {
        // given
        long invalidBudget = 0;

        // when
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> service.createPlan(invalidBudget));

        // then
        assertTrue(exception.getMessage().contains("Budget"));
    }

    @Test
    void explainsWhenNoSnapshotOrPriceLevelsExist() {
        // given
        when(repository.findLatestSnapshotStatus()).thenReturn(Optional.empty());

        // when
        BudgetPlanService.BudgetPlan noSnapshot = service.createPlan(10_000);

        // then
        assertFalse(noSnapshot.listingPricesAvailable());
        assertEquals(10_000, noSnapshot.remainingCopper());

        // given
        BudgetPlanSnapshotRow status = mock(BudgetPlanSnapshotRow.class);
        when(status.getScannedAt()).thenReturn(Instant.now());
        when(status.getHasPriceLevels()).thenReturn(false);
        when(repository.findLatestSnapshotStatus()).thenReturn(Optional.of(status));

        // when
        BudgetPlanService.BudgetPlan noLevels = service.createPlan(10_000);

        // then
        assertFalse(noLevels.listingPricesAvailable());
        verify(repository, org.mockito.Mockito.never()).findCandidates(any(), any(), any(), any(Integer.class));
    }

    @Test
    void doesNotPlanFromAStaleSnapshot() {
        // given
        BudgetPlanSnapshotRow status = mock(BudgetPlanSnapshotRow.class);
        when(status.getScannedAt()).thenReturn(Instant.now().minus(Duration.ofDays(2)));
        when(status.getHasPriceLevels()).thenReturn(true);
        when(repository.findLatestSnapshotStatus()).thenReturn(Optional.of(status));

        // when
        BudgetPlanService.BudgetPlan plan = service.createPlan(10_000);

        // then
        assertTrue(plan.stale());
        assertTrue(plan.listingPricesAvailable());
        assertTrue(plan.recommendations().isEmpty());
        verify(repository, org.mockito.Mockito.never()).findCandidates(any(), any(), any(), any(Integer.class));
    }

    @Test
    void combinesEligibleVariantsWithoutExceedingBudget() {
        // given
        BudgetPlanSnapshotRow status = mock(BudgetPlanSnapshotRow.class);
        when(status.getScannedAt()).thenReturn(Instant.now());
        when(status.getHasPriceLevels()).thenReturn(true);
        when(repository.findLatestSnapshotStatus()).thenReturn(Optional.of(status));
        List<BudgetPlanCandidateRow> rows = List.of(candidate("A", 6_000, 12_000),
                candidate("B", 5_000, 10_000), candidate("C", 5_000, 10_000));
        when(repository.findCandidates(any(), any(), any(), eq(751)))
                .thenReturn(rows);

        // when
        BudgetPlanService.BudgetPlan plan = service.createPlan(10_000);

        // then
        assertEquals(10_000, plan.investedCopper());
        assertEquals(0, plan.remainingCopper());
        assertEquals(20_000, plan.expectedProfitCopper());
        assertEquals(2, plan.recommendations().size());
        assertTrue(plan.listingPricesAvailable());
        assertFalse(plan.stale());
    }

    private BudgetPlanCandidateRow candidate(String key, long buyout, long profit) {
        BudgetPlanCandidateRow row = mock(BudgetPlanCandidateRow.class);
        when(row.getItemKey()).thenReturn(key);
        when(row.getItemId()).thenReturn(1);
        when(row.getName()).thenReturn(key);
        when(row.getBuyoutPriceCopper()).thenReturn(buyout);
        when(row.getQuantityAtPrice()).thenReturn(10L);
        when(row.getReferencePriceCopper()).thenReturn(buyout + profit);
        when(row.getNetSellPriceCopper()).thenReturn(buyout + profit);
        when(row.getExpectedProfitCopper()).thenReturn(profit);
        when(row.getRoi()).thenReturn(BigDecimal.valueOf(profit).divide(BigDecimal.valueOf(buyout), 6,
                java.math.RoundingMode.HALF_UP));
        when(row.getHistoryDays()).thenReturn(7L);
        when(row.getScannedAt()).thenReturn(Instant.now());
        return row;
    }
}
