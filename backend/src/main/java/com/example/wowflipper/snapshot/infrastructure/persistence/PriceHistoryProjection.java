package com.example.wowflipper.snapshot.infrastructure.persistence;

import java.time.LocalDate;

public interface PriceHistoryProjection {
  LocalDate getDay();
  long getMinPriceCopper();
  long getMaxPriceCopper();
  long getAvailableQuantity();
}
