# Frontend Change Log

## Unreleased

- Move the Flip Budget Planner from Overview to its own tab.

## 1.6.1 — Clarify missing listing prices (2026-12-17)

- Show item icons and quality styling in budget planner recommendations.
- Explain that the saved-database export contains aggregate prices only and direct users to sync the completed full-scan export.
- Tell users to enable Auctionator's alternate slower scan mode when listing-level prices are unavailable.

## 1.6.0 — Plan flips within a gold budget (2026-12-17)

- Add an Overview budget planner with a locally remembered gold budget, selected opportunities, total investment, remaining budget, and estimated net profit.
- Clearly explain when listing-level prices are unavailable, market data is stale, or bounded planning omits lower-ranked candidates.

## 1.5.0 — Highlight unusual low prices on Overview (2026-12-14)

- Add a readable, paginated Overview section for current low-buyout anomalies with median discount, estimated net profit per unit, ROI, quantity, and history depth.
- Clarify that these are suspicious prices to review and that total listed quantity may not be available at the lowest displayed price.

## 1.4.0 — Group identical market items (2026-12-13)

- Browse market results grouped by base item ID, with expandable rows showing each variant's full Auctionator key, price, quantity, and detail/history link.
- Keep individual variant browsing available and paginate grouped results by base item.

## 1.3.0 — Explain and review price anomaly alerts (2026-12-12)

- Show observed prices, median references, configured threshold limits, and history depth for each alert.
- Let users mark alerts reviewed in the current browser without changing flip safety filters.
- Clearly count items that have insufficient history for reliable recommendations.

## 1.2.0 — Show crafting market confidence and liquidity (2026-12-12)

- Show reagent and output supply, age of snapshot prices, and seven-day history coverage beside crafting estimates.
- Explain auction-house fees, copper rounding, and estimate limits so potential profit is not presented as a guaranteed sale.

## 1.1.0 — Synchronize Blizzard profession recipes (2026-12-11)

- Show professions from Blizzard and add-on catalogs, and sync API recipes for selected professions with progress and fallback messaging.

## 1.0.8 — Select crafting professions (2026-12-09)

- Add a crafting opportunities page with a persistent profession multi-select and recipe cost/profit details.

## 1.0.7 — Price anomaly alerts (2026-12-09)

- Alert during synchronization on suspicious buyouts, unusually high bids, and daily history outliers, including the observed and reference prices.

## 1.0.6 — Buyout and bid flip prices (2026-12-09)

- Show current Buyout and next Bid prices side by side, with the maximum purchase price for the configured ROI beside each.

## 1.0.5 — Item rarity colors (2026-12-09)

- Color item names by their WoW quality in the market, flips, and item details.

## 1.0.4 — Interactive item price chart (2026-12-09)

- Added date and gold-value axes with hover details for daily low, high, and available quantity.

## 1.0.3 — Flip pagination and risk filter (2026-12-09)

- Added selectable flip page sizes, page navigation, and a toggle to include low-quantity opportunities.

## 1.0.2 — Item icons (2026-12-09)

- Show item icons in market, item, and flip views when media is available, with a letter fallback otherwise.

## 1.0.1 — Category labels (2026-12-09)

- Replaced generic class and type placeholders with readable WoW item category names throughout market, item, and flip views.

## 1.0.0 — Baseline (2026-12-08)

- Established the React and TypeScript application with dashboard, market browsing, item history, flip analysis, and snapshot synchronization with visible progress.
