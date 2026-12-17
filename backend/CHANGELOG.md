# Backend Change Log

## 1.6.0 — Recommend flips within a gold budget (2026-12-17)

- Preserve Auctionator Buyout quantities and total prices by unit-price level in snapshots.
- Add a budget-plan API that applies existing history, stale-data, anomaly, and ROI rules, then selects affordable one-unit-per-variant recommendations.
- Pin the Maven Site Plugin version explicitly so IDE Maven imports resolve the same plugin as the wrapper build.

## 1.5.0 — List actionable low-buyout anomalies (2026-12-14)

- Add a paginated endpoint for current low-buyout anomalies, ranked by estimated after-fee unit profit and ROI.
- Return available quantity and price-history depth without treating total listed supply as quantity available at the displayed lowest price.

## 1.4.0 — Paginate market results by item group (2026-12-13)

- Add a grouped market endpoint that pages by base item ID and returns each matching item's complete variant list with its original Auctionator key.
- Sort groups by their lowest variant price or combined available quantity while preserving individual variant data.

## 1.3.0 — Explain and configure price anomalies (2026-12-12)

- Configure anomaly factors and persist the limits and evidence depth used for each scan.
- Count items with insufficient history separately so they are not mistaken for normal-priced opportunities.

## 1.2.0 — Explain crafting market estimates (2026-12-12)

- Return reagent and output availability, output Buyout, snapshot age, and recipe input capacity with crafting opportunities.
- Round historical prices, auction-house fees, and net revenue down to whole copper and expose the fee per craft.

## 1.1.0 — Merge Blizzard and add-on profession catalogs (2026-12-11)

- Load selected profession and recipe data from Blizzard's static Game Data API, with per-product namespace configuration.
- Preserve API and add-on recipe sources separately; prefer complete API entries and retain add-on data as fallback.

## 1.0.12 — Preserve crafting recipes during price analysis (2026-12-09)

- Keep exported professions and recipes when the anomaly detector creates the analyzed snapshot.

## 1.0.11 — Store and calculate crafting flips (2026-12-09)

- Persist exported profession recipes and calculate opportunities from material Buyouts and seven-day output medians.
- Keep unsupported or incomplete recipes out of recommendations.

## 1.0.10 — Unified Blizzard item metadata (2026-12-09)

- Resolve item names and category labels from Blizzard's static Game Data API, with bounded caching and snapshot metadata fallback.
- Configure the API locale with `WOWFLIPPER_BNET_LOCALE`; preserve full Auctionator variant keys.

## 1.0.9 — Repair Flyway anomaly migrations (2026-12-09)

- Restored the applied V5 migration checksum, made V6 tolerate databases without the optional earlier constraint, and moved missing anomaly detail columns and checks into V7.

## 1.0.8 — Detect suspicious market prices (2026-12-09)

- Flag buyouts below half or above three times the seven-day median, and flag bids above three times the median.
- Exclude flagged purchase prices from flips and remove outlier daily lows from stored price history while retaining the raw snapshot.

## 1.0.7 — Separate auction purchase prices (2026-12-09)

- Persist Buyout and next Bid prices independently and expose the maximum purchase price for the configured ROI in flip results.

## 1.0.6 — Database flip pagination (2026-12-09)

- Calculate, filter, sort, and page flip candidates in PostgreSQL to avoid loading the full result set into the application.

## 1.0.5 — Flip pagination and risk filter (2026-12-09)

- Added server-backed flip pagination and a default filter for opportunities with fewer than 10 available items.

## 1.0.4 — Item icon media (2026-12-09)

- Persist icon file IDs from add-on exports and resolve Blizzard item media on demand with bounded caching.

## 1.0.0 — Baseline (2026-12-08)

- Established the layered Spring Boot API with PostgreSQL/JPA persistence, Flyway migrations, safe Auctionator SavedVariables import, market history, flip analysis, and sync monitoring.

## 1.0.1 — Faster history imports (2026-12-08)

- Replaced per-row history lookups with batched PostgreSQL upserts while preserving daily min, max, and quantity merging.

## 1.0.2 — Faster snapshot item imports (2026-12-08)

- Replaced JPA item saves with parameterized JDBC batches to avoid per-entity persistence overhead during snapshot imports.
- Added item insert timing to sync logs for easier performance tracking.

## 1.0.3 — Repository-managed batch persistence (2026-12-08)

- Moved snapshot item batching and daily history upserts behind Spring Data repository operations.
- Switched snapshot items to Hibernate JDBC batching while keeping PostgreSQL history upserts in a repository fragment.
