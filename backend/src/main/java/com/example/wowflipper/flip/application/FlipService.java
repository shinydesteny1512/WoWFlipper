package com.example.wowflipper.flip.application;

import com.example.wowflipper.flip.domain.FlipCandidate;
import com.example.wowflipper.flip.domain.FlipCriteria;
import com.example.wowflipper.flip.infrastructure.FlipJpaRepository;
import com.example.wowflipper.flip.infrastructure.FlipPageRow;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

@Service
public class FlipService {
    private final FlipJpaRepository repository;
    private final double auctionHouseCut;
    private final double minimumRoi;
    private final Duration staleAfter;

    public FlipService(FlipJpaRepository repository,
                       @Value("${wowflipper.market.auction-house-cut:0.05}") double auctionHouseCut,
                       @Value("${wowflipper.market.minimum-roi:0.10}") double minimumRoi,
                       @Value("${wowflipper.market.stale-after:PT24H}") Duration staleAfter) {
        this.repository = repository;
        this.auctionHouseCut = auctionHouseCut;
        this.minimumRoi = minimumRoi;
        this.staleAfter = staleAfter;
    }

    public FlipPage findFlips(int page, int size, boolean includeRisky) {
        if (page < 0) {
            throw new IllegalArgumentException("Page must be zero or greater");
        }
        if (size != 25 && size != 50 && size != 100) {
            throw new IllegalArgumentException("Page size must be 25, 50, or 100");
        }

        Instant staleBefore = Instant.now().minus(staleAfter);
        List<FlipPageRow> rows = queryPage(page, size, includeRisky, staleBefore);
        FlipPageRow totals = rows.isEmpty() && page > 0
                ? queryPage(0, 1, includeRisky, staleBefore).stream().findFirst().orElse(null)
                : rows.stream().findFirst().orElse(null);
        List<FlipCandidate> items = rows.stream().map(FlipService::toCandidate).toList();
        long total = totals == null ? 0 : totals.getTotal();
        long totalExpectedProfitCopper = totals == null ? 0 : totals.getTotalExpectedProfitCopper();
        int totalPages = (int) ((total + size - 1) / size);
        return new FlipPage(items, page, size, total, totalPages, totalExpectedProfitCopper, includeRisky);
    }

    private List<FlipPageRow> queryPage(int page, int size, boolean includeRisky, Instant staleBefore) {
        return repository.findLatestFlipPage(
                BigDecimal.valueOf(1 - auctionHouseCut),
                BigDecimal.valueOf(minimumRoi),
                staleBefore,
                includeRisky,
                size,
                (long) page * size);
    }

    private static FlipCandidate toCandidate(FlipPageRow row) {
        return new FlipCandidate(row.getItemKey(), row.getItemId(), row.getName(), row.getClassId(), row.getClassName(),
                row.getSubclassId(), row.getSubclassName(), row.getQuality(), row.getAvailableQuantity(),
                row.getCurrentPriceCopper(), row.getReferencePriceCopper(), row.getNetSellPriceCopper(),
                row.getExpectedProfitCopper(), row.getRoi(), row.getHistoryDays(), row.getScannedAt(),
                row.getRecommended(), row.getStale(), row.getIconFileId(), row.getCurrentBuyoutPriceCopper(),
                row.getCurrentBidPriceCopper(), row.getMaximumPurchasePriceCopper());
    }

    public FlipCriteria criteria() {
        return new FlipCriteria(auctionHouseCut, minimumRoi, staleAfter);
    }

    public record FlipPage(List<FlipCandidate> items, int page, int size, long total, int totalPages,
                           long totalExpectedProfitCopper, boolean includeRisky) {
    }
}
