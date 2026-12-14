# WoWFlipper Ideas

This file lists collected ideas that are not yet implemented. Completed ideas are recorded in [archive_idea.md](archive_idea.md). Each numbered entry is independent and can be prioritized, refined, or declined on its own.

**Next idea ID:** `IDEA-020`

---

## IDEA-001 — Import Blizzard Auction House snapshots

- **Status:** Collected; not implemented
- **Goal:** Let the backend import Blizzard's published Auction House data as an additional market source, alongside Auctionator exports.
- **Scope:** Use OAuth client credentials in the Spring backend. Read connected-realm auctions for realm-bound items and the regional commodities endpoint for commodity items. Record the source and both fetch time and source update time; preserve idempotent imports.
- **User experience:** A frontend refresh can fetch the newest snapshot published by Blizzard. It cannot force an immediate in-game scan; Blizzard publishes auction data on its own update interval.
- **Feasibility checks:** Confirm the API serves the user's game version and realm. Blizzard's endpoints describe official connected realms, so they may not represent private or otherwise unsupported servers. Compare its item/variant identifiers with Auctionator keys before merging data.
- **References:** [WoW Game Data API](https://community.developer.battle.net/documentation/world-of-warcraft/game-data-apis), [OAuth guide](https://develop.battle.net/documentation/guides/using-oauth)

---

## IDEA-004 — Add internationalization and translations

- **Status:** Collected; not implemented
- **Goal:** Let users use WoWFlipper in multiple languages.
- **Scope:** Internationalize user-facing frontend text and API error messages, add translation catalogs, and format dates and numbers according to the selected locale.
- **Feasibility checks:** Choose initial locales, decide how the user's locale is selected and persisted, and keep item names and game-provided category labels distinct from WoWFlipper's translated interface text.

---

## IDEA-005 — Make snapshot synchronization a durable background job

- **Status:** Collected; not implemented
- **Goal:** Keep long imports reliable when the browser disconnects or the backend restarts.
- **Scope:** Return a synchronization job ID immediately, process the import in the background, and persist its state and progress so the frontend can reconnect and continue monitoring it. Define cancellation and restart behavior.
- **Feasibility checks:** Preserve the current single-import-at-a-time rule, idempotency, and transactional snapshot writes. Keep the local-only deployment simple; a distributed queue is likely unnecessary.

---

## IDEA-008 — Define snapshot and bundled-data lifecycle

- **Status:** Collected; not implemented
- **Goal:** Control database growth and avoid making every backend release carry development-only market data.
- **Scope:** Decide how many full snapshots and daily history rows to retain, and provide cleanup or archival tooling. Keep the large bundled Auctionator snapshot available as optional seed data without necessarily packaging it in every production artifact.
- **Feasibility checks:** Preserve the latest usable snapshot, required history for flip calculations, and a documented way to seed a new local database without WoW.

---

## IDEA-013 — Add frontend route and synchronization tests

- **Status:** Collected; not implemented
- **Goal:** Cover important user flows, not only isolated shared components and helpers.
- **Scope:** Test route loading, API failures, snapshot synchronization and progress polling, market filters, and flip/crafting pagination using mocked API responses.
- **Feasibility checks:** Keep tests focused on observable behavior and avoid reproducing business logic inside test code.

---

## IDEA-016 — Show market stability and supply context for flips

- **Status:** Collected; not implemented
- **Goal:** Help users judge how much confidence to place in estimated resale prices for ordinary flip opportunities.
- **Scope:** Extend flip results with concise evidence from the existing daily price history, such as price range or volatility and recent listed quantity. Link to or reveal the fuller item history without overcrowding the main table. Explain that listed quantity describes visible supply, not actual sales or demand.
- **Business rules:** Keep the existing median-based profit estimate and eligibility rules unless measured evidence supports a change. Treat thin, volatile, or high-supply history as decision context rather than a guarantee that an item will or will not sell.
- **Technical notes:** Flip selection currently checks the seven-day median, at least three history days, stale snapshots, anomaly exclusions, and current available quantity. The flip table exposes history-day count and current quantity, while the item-history data already stores daily minimum, maximum, and available quantity. These history signals are not currently summarized alongside flip recommendations.
- **Feasibility checks:** Keep supply and price variability separate from sell-through claims; Auctionator listing snapshots do not establish completed sales. Validate any confidence score or eligibility change against longer history before introducing it.

---

## IDEA-017 — Track selected items against target buy prices

- **Status:** Collected; not implemented
- **Goal:** Let users monitor specific Auctionator item variants and see when a new synchronized snapshot reaches a price they would consider buying.
- **Scope:** Add a watchlist from market and item-detail views, preserve each full variant key, and let users set or adjust a target buyout price. Show current price, target status, available quantity, and recent history on the dashboard after each manual snapshot sync.
- **Business rules:** A target match is an in-app signal based on the latest imported snapshot, not a live Auction House alert or purchase guarantee. Keep variants separate because their stats can change their value.
- **Technical notes:** The tool currently has algorithmic flip pages and item history, but no persistent user-selected targets. Batch current-price lookup for the watchlist rather than issuing one API request per item. Decide whether this single-user local tool should persist the list in browser storage or the backend database.
- **Feasibility checks:** Preserve the local-only deployment and make clear that updates occur only after a new snapshot is imported; the app cannot initiate an in-game scan.

---

## IDEA-018 — Plan flip recommendations within a gold budget

- **Status:** Collected; not implemented
- **Goal:** Recommend a set of affordable flips based on the amount of gold the user is willing to invest.
- **Scope:** Add a UI to enter and retain a manual gold budget. Select eligible opportunities whose combined buyout cost stays within that budget, then show the proposed purchases, invested and remaining gold, and estimated combined net profit after auction-house fees. Optimize the selection for total estimated profit rather than simply showing every individually eligible flip. Keep recommendations advisory; do not place purchases.
- **Business rules:** Apply existing stale-data, anomaly, history, and ROI rules. Base committed budget recommendations on buyouts; bids are uncertain and should not be treated as guaranteed purchases. Present projected profit as an estimate, not guaranteed income.
- **Technical notes:** Prices and calculations use integer copper internally; accept/display gold without floating-point rounding errors. The add-on receives individual Auctionator entries on a completed full scan, including stack quantity and total buyout/next-bid amounts, but currently converts them to per-unit prices and aggregates them by item key. Preserve the individual price levels or auction lots in the export and database so the planner can budget against actual lot costs and quantities. The saved-database fallback exposes only an aggregate current price and quantity, so it cannot produce an equally precise budget plan.
- **Feasibility checks:** Use listing-level data from a completed full scan for budget plans; clearly indicate when only aggregate saved-scan data is available. Decide how to handle budget changes, no affordable candidates, and ties between plans. Keep the entered budget local to this single-user installation unless cross-browser persistence becomes a requirement.
