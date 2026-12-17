package com.example.wowflipper.flip.domain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class BudgetPlanOptimizer {
    private static final int MAX_CANDIDATES = 750;
    private static final int MAX_FRONTIER_STATES = 2_000;

    public Result optimize(long budgetCopper, List<BudgetPlanCandidate> candidates) {
        if (budgetCopper < 0) throw new IllegalArgumentException("Budget must not be negative");

        boolean limited = candidates.size() > MAX_CANDIDATES;
        List<BudgetPlanCandidate> pool = candidates.stream()
                .sorted(Comparator.comparing(BudgetPlanCandidate::roi).reversed()
                        .thenComparing(BudgetPlanCandidate::expectedProfitCopper, Comparator.reverseOrder())
                        .thenComparing(BudgetPlanCandidate::itemKey))
                .limit(MAX_CANDIDATES)
                .toList();

        List<PlanState> frontier = List.of(new PlanState(0, 0, null, null));
        for (BudgetPlanCandidate candidate : pool) {
            if (candidate.buyoutPriceCopper() <= 0 || candidate.expectedProfitCopper() <= 0) continue;
            List<PlanState> added = new ArrayList<>(frontier.size());
            for (PlanState state : frontier) {
                if (candidate.buyoutPriceCopper() <= budgetCopper - state.spentCopper()) {
                    added.add(new PlanState(state.spentCopper() + candidate.buyoutPriceCopper(),
                            Math.addExact(state.expectedProfitCopper(), candidate.expectedProfitCopper()),
                            state, candidate));
                }
            }
            frontier = paretoFrontier(frontier, added);
            if (frontier.size() > MAX_FRONTIER_STATES) {
                frontier = compress(frontier);
                limited = true;
            }
        }

        PlanState best = frontier.getLast();
        List<BudgetPlanCandidate> selected = new ArrayList<>();
        for (PlanState state = best; state.candidate() != null; state = state.previous()) {
            selected.add(state.candidate());
        }
        selected.sort(Comparator.comparing(BudgetPlanCandidate::expectedProfitCopper).reversed()
                .thenComparing(BudgetPlanCandidate::itemKey));
        return new Result(best.spentCopper(), best.expectedProfitCopper(), List.copyOf(selected), limited, pool.size());
    }

    private List<PlanState> paretoFrontier(List<PlanState> existing, List<PlanState> added) {
        List<PlanState> merged = new ArrayList<>(existing.size() + added.size());
        int existingIndex = 0;
        int addedIndex = 0;
        long bestProfit = -1;
        while (existingIndex < existing.size() || addedIndex < added.size()) {
            PlanState next;
            if (addedIndex == added.size() || (existingIndex < existing.size()
                    && existing.get(existingIndex).spentCopper() < added.get(addedIndex).spentCopper())) {
                next = existing.get(existingIndex++);
            } else if (existingIndex == existing.size()
                    || added.get(addedIndex).spentCopper() < existing.get(existingIndex).spentCopper()) {
                next = added.get(addedIndex++);
            } else {
                PlanState current = existing.get(existingIndex++);
                PlanState withCandidate = added.get(addedIndex++);
                next = withCandidate.expectedProfitCopper() > current.expectedProfitCopper()
                        ? withCandidate : current;
            }
            if (next.expectedProfitCopper() > bestProfit) {
                merged.add(next);
                bestProfit = next.expectedProfitCopper();
            }
        }
        return merged;
    }

    private List<PlanState> compress(List<PlanState> frontier) {
        List<PlanState> compressed = new ArrayList<>(MAX_FRONTIER_STATES);
        int previousIndex = -1;
        for (int sample = 0; sample < MAX_FRONTIER_STATES; sample++) {
            int index = (int) Math.round((double) sample * (frontier.size() - 1)
                    / (MAX_FRONTIER_STATES - 1));
            if (index != previousIndex) compressed.add(frontier.get(index));
            previousIndex = index;
        }
        return compressed;
    }

    public record Result(long investedCopper, long expectedProfitCopper,
                         List<BudgetPlanCandidate> recommendations, boolean limited, int candidatesConsidered) {
    }

    private record PlanState(long spentCopper, long expectedProfitCopper,
                             PlanState previous, BudgetPlanCandidate candidate) {
    }
}
