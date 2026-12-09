package com.example.wowflipper.flip.domain;

import java.time.Duration;

public record FlipCriteria(double auctionHouseCut, double minimumRoi, Duration staleAfter) {
}
