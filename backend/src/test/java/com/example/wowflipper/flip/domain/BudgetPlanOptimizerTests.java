package com.example.wowflipper.flip.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class BudgetPlanOptimizerTests {
    private final BudgetPlanOptimizer optimizer = new BudgetPlanOptimizer();

    @Test
    void rejectsNegativeBudgets() {
        // given
        long invalidBudget = -1;

        // when
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> optimizer.optimize(invalidBudget, List.of()));

        // then
        assertEquals("Budget must not be negative", exception.getMessage());
    }

    @Test
    void selectsTheHighestCombinedProfitWithinTheBudget() {
        // given
        List<BudgetPlanCandidate> candidates = List.of(candidate("A", 6, 12),
                candidate("B", 5, 10), candidate("C", 5, 10));

        // when
        BudgetPlanOptimizer.Result result = optimizer.optimize(10, candidates);

        // then
        assertEquals(10, result.investedCopper());
        assertEquals(20, result.expectedProfitCopper());
        assertEquals(List.of("B", "C"), result.recommendations().stream()
                .map(BudgetPlanCandidate::itemKey).sorted().toList());
        assertTrue(!result.limited());
    }

    @Test
    void boundsCandidatePoolForLargeMarkets() {
        // given
        List<BudgetPlanCandidate> candidates = new ArrayList<>();
        for (int index = 0; index < 751; index++) {
            candidates.add(candidate("item-" + index, 1, 1));
        }

        // when
        BudgetPlanOptimizer.Result result = optimizer.optimize(1, candidates);

        // then
        assertTrue(result.limited());
        assertEquals(750, result.candidatesConsidered());
        assertEquals(1, result.recommendations().size());
    }

    @Test
    void boundsTheParetoFrontierWhenManyCombinationsAreAvailable() {
        // given
        List<BudgetPlanCandidate> candidates = new ArrayList<>();
        for (int cost = 1; cost <= 80; cost++) {
            candidates.add(candidate("item-" + cost, cost, cost));
        }

        // when
        BudgetPlanOptimizer.Result result = optimizer.optimize(3_240, candidates);

        // then
        assertTrue(result.limited());
        assertEquals(80, result.recommendations().size());
        assertEquals(3_240, result.investedCopper());
    }

    private BudgetPlanCandidate candidate(String itemKey, long price, long profit) {
        return new BudgetPlanCandidate(itemKey, 1, itemKey, null, null, price, 1,
                price + profit, price + profit, profit, BigDecimal.valueOf(profit)
                .divide(BigDecimal.valueOf(price), 6, java.math.RoundingMode.HALF_UP), 7);
    }
}
