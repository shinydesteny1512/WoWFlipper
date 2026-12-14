package com.example.wowflipper.market.application;

import com.example.wowflipper.market.infrastructure.LowBuyoutOpportunityJpaRepository;
import com.example.wowflipper.market.infrastructure.LowBuyoutOpportunityRow;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;

@Service
public class LowBuyoutOpportunityService {
    private static final int PAGE_SIZE = 8;

    private final LowBuyoutOpportunityJpaRepository repository;
    private final BigDecimal sellPriceFactor;

    public LowBuyoutOpportunityService(
            LowBuyoutOpportunityJpaRepository repository,
            @Value("${wowflipper.market.auction-house-cut:0.05}") BigDecimal auctionHouseCut) {
        if (auctionHouseCut.signum() < 0 || auctionHouseCut.compareTo(BigDecimal.ONE) >= 0) {
            throw new IllegalArgumentException("Auction house cut must be in [0, 1)");
        }
        this.repository = repository;
        this.sellPriceFactor = BigDecimal.ONE.subtract(auctionHouseCut);
    }

    public LowBuyoutOpportunityPage findLatest(int page) {
        if (page < 0) {
            throw new IllegalArgumentException("Page must be zero or greater");
        }

        List<LowBuyoutOpportunityRow> rows = repository.findLatestLowBuyoutOpportunities(
                sellPriceFactor, PAGE_SIZE, (long) page * PAGE_SIZE);
        LowBuyoutOpportunityRow totals = rows.stream().findFirst().orElse(null);
        List<LowBuyoutOpportunity> items = rows.stream()
                .filter(row -> row.getItemKey() != null)
                .map(LowBuyoutOpportunityService::toOpportunity)
                .toList();
        long total = totals == null ? 0 : totals.getTotal();
        int totalPages = Math.toIntExact((total + PAGE_SIZE - 1) / PAGE_SIZE);
        return new LowBuyoutOpportunityPage(items, page, PAGE_SIZE, total, totalPages);
    }

    private static LowBuyoutOpportunity toOpportunity(LowBuyoutOpportunityRow row) {
        return new LowBuyoutOpportunity(row.getItemKey(), row.getItemId(), row.getName(), row.getQuality(),
                row.getIconFileId(), row.getAvailableQuantity(), row.getBuyoutPriceCopper(),
                row.getReferencePriceCopper(), row.getDiscountRatio(), row.getHistoryDays(), row.getNetSellPriceCopper(),
                row.getExpectedProfitCopper(), row.getRoi());
    }

    public record LowBuyoutOpportunityPage(List<LowBuyoutOpportunity> items, int page, int size,
                                           long total, int totalPages) { }

    public record LowBuyoutOpportunity(String itemKey, int itemId, String name, Integer quality,
                                       Long iconFileId, long availableQuantity, long buyoutPriceCopper,
                                       long referencePriceCopper, BigDecimal discountRatio,
                                       int historyDays, long netSellPriceCopper,
                                       long expectedProfitCopper, BigDecimal roi) { }
}
