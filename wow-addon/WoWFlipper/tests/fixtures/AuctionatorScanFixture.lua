-- Sanitized Auctionator-shaped records with synthetic item IDs and prices.
return {
  entries = {
    {
      itemLink = "item:160001::::::::",
      replicateInfo = { [3] = 4, [8] = 1000, [9] = 500, [10] = 8000, [11] = 4000, [17] = 160001 },
    },
    {
      itemLink = "item:160001::::::::",
      replicateInfo = { [3] = 3, [8] = 600, [9] = 0, [10] = 5000, [11] = 0, [17] = 160001 },
    },
    {
      itemLink = "item:160001::::::::",
      replicateInfo = { [3] = 2, [8] = 9000, [9] = 0, [10] = 9000, [11] = 0, [17] = 160001 },
    },
    {
      itemLink = "item:160002::::::::",
      replicateInfo = { [3] = 0, [8] = 100, [9] = 0, [10] = 0, [11] = 0, [17] = 160002 },
    },
    {
      itemLink = "item:160003::::::::",
      replicateInfo = { [3] = 2, [8] = 1000, [9] = 0, [10] = 0, [11] = 2500, [17] = 160003 },
    },
  },
  variantKeys = {
    { "160001", "160001" },
    { "160001", "160001" },
    { "gr:160001:7", "160001" },
    { "160002" },
    { "p:160003" },
  },
  savedRecords = {
    {
      itemKey = "g:160004:620", itemData = { m = 2500 },
      latest = { available = 6 }, history = { { rawDay = 20000, minSeen = 2100 } },
    },
    {
      itemKey = "p:160005", itemData = { m = 300 },
      latest = { available = 2 }, history = { { rawDay = 19999, minSeen = 280 } },
    },
    {
      itemKey = "broken", itemData = { m = 100 }, latest = { available = 1 }, history = {},
    },
    {
      itemKey = "160006", itemData = { m = 400 }, latest = { available = 0 }, history = {},
    },
  },
  history = {
    { rawDay = 19992, minSeen = 100, maxSeen = 120, available = 4 },
    { rawDay = 19993, minSeen = 110, maxSeen = 125 },
    { rawDay = 20000, minSeen = 120, maxSeen = 130, available = 2 },
  },
}
