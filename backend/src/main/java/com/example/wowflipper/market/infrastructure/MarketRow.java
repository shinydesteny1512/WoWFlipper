package com.example.wowflipper.market.infrastructure;

import java.time.Instant;

public interface MarketRow {
  String getItemKey();
  int getItemId();
  String getItemName();
  int getClassId();
  String getClassName();
  int getSubclassId();
  String getSubclassName();
  Integer getQuality();
  Long getIconFileId();
  Long getBuyoutPriceCopper();
  Long getBidPriceCopper();
  long getUnitPriceCopper();
  long getAvailableQuantity();
  Instant getCompletedAt();
}
