package com.example.wowflipper.flip.application;

import com.example.wowflipper.flip.domain.BudgetPlanCandidate;
import com.example.wowflipper.flip.domain.BudgetPlanOptimizer;
import com.example.wowflipper.flip.infrastructure.BudgetPlanCandidateRow;
import com.example.wowflipper.flip.infrastructure.BudgetPlanJpaRepository;
import com.example.wowflipper.flip.infrastructure.BudgetPlanSnapshotRow;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

@Service
public class BudgetPlanService {
    private static final long MAX_BUDGET_COPPER = 9_000_000_000_000L;
    private static final int MAX_CANDIDATES = 750;

    private final BudgetPlanJpaRepository repository;
    private final BudgetPlanOptimizer optimizer;
    private final double auctionHouseCut;
    private final double minimumRoi;
    private final Duration staleAfter;

    public BudgetPlanService(BudgetPlanJpaRepository repository,
                             @Value("${wowflipper.market.auction-house-cut:0.05}") double auctionHouseCut,
                             @Value("${wowflipper.market.minimum-roi:0.10}") double minimumRoi,
                             @Value("${wowflipper.market.stale-after:PT24H}") Duration staleAfter) {
        this.repository = repository;
        this.optimizer = new BudgetPlanOptimizer();
        this.auctionHouseCut = auctionHouseCut;
        this.minimumRoi = minimumRoi;
        this.staleAfter = staleAfter;
    }

    public BudgetPlan createPlan(long budgetCopper) {
        if (budgetCopper <= 0 || budgetCopper > MAX_BUDGET_COPPER) {
            throw new IllegalArgumentException("Budget must be positive and no greater than 900 million gold");
        }

        Optional<BudgetPlanSnapshotRow> latest = repository.findLatestSnapshotStatus();
        if (latest.isEmpty()) return emptyPlan(budgetCopper, false, false);

        Instant staleBefore = Instant.now().minus(staleAfter);
        BudgetPlanSnapshotRow snapshot = latest.get();
        boolean stale = snapshot.getScannedAt().isBefore(staleBefore);
        if (stale || !snapshot.getHasPriceLevels()) {
            return emptyPlan(budgetCopper, stale, snapshot.getHasPriceLevels());
        }

        List<BudgetPlanCandidateRow> rows = repository.findCandidates(staleBefore,
                BigDecimal.valueOf(1 - auctionHouseCut), BigDecimal.valueOf(minimumRoi), MAX_CANDIDATES + 1);
        List<BudgetPlanCandidate> candidates = rows.stream().limit(MAX_CANDIDATES)
                .map(BudgetPlanService::toCandidate).toList();
        BudgetPlanOptimizer.Result result = optimizer.optimize(budgetCopper, candidates);
        boolean searchLimited = result.limited() || rows.size() > MAX_CANDIDATES;
        List<BudgetPlanItem> recommendations = result.recommendations().stream()
                .map(BudgetPlanService::toItem).toList();

        return new BudgetPlan(budgetCopper, result.investedCopper(), budgetCopper - result.investedCopper(),
                result.expectedProfitCopper(), stale, true, searchLimited, result.candidatesConsidered(),
                auctionHouseCut, minimumRoi, recommendations);
    }

    private BudgetPlan emptyPlan(long budgetCopper, boolean stale, boolean listingPricesAvailable) {
        return new BudgetPlan(budgetCopper, 0, budgetCopper, 0, stale, listingPricesAvailable,
                false, 0, auctionHouseCut, minimumRoi, List.of());
    }

    private static BudgetPlanCandidate toCandidate(BudgetPlanCandidateRow row) {
        return new BudgetPlanCandidate(row.getItemKey(), row.getItemId(), row.getName(), row.getQuality(),
                row.getIconFileId(), row.getBuyoutPriceCopper(), row.getQuantityAtPrice(),
                row.getReferencePriceCopper(), row.getNetSellPriceCopper(), row.getExpectedProfitCopper(),
                row.getRoi(), row.getHistoryDays());
    }

    private static BudgetPlanItem toItem(BudgetPlanCandidate candidate) {
        return new BudgetPlanItem(candidate.itemKey(), candidate.itemId(), candidate.name(), candidate.quality(),
                candidate.iconFileId(), candidate.buyoutPriceCopper(), candidate.quantityAtPrice(),
                candidate.referencePriceCopper(), candidate.netSellPriceCopper(), candidate.expectedProfitCopper(),
                candidate.roi(), candidate.historyDays());
    }

    public record BudgetPlan(long budgetCopper, long investedCopper, long remainingCopper,
                             long expectedProfitCopper, boolean stale,
                             boolean listingPricesAvailable, boolean searchLimited, int candidatesConsidered,
                             double auctionHouseCut, double minimumRoi, List<BudgetPlanItem> recommendations) {
        public BudgetPlan {
            recommendations = List.copyOf(recommendations);
        }
    }

    public record BudgetPlanItem(String itemKey, int itemId, String name, Integer quality, Long iconFileId,
                                 long buyoutPriceCopper, long quantityAtPrice, long referencePriceCopper,
                                 long netSellPriceCopper, long expectedProfitCopper,
                                 BigDecimal roi, long historyDays) {
    }
}
