package com.example.wowflipper.market.domain;

import java.time.LocalDate;

public record PriceHistoryPoint(
        LocalDate day,
        long minPriceCopper,
        long maxPriceCopper,
        long availableQuantity
) {
}
