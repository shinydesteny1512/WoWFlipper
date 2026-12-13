# WoWFlipper Ideas

This file is a backlog of ideas only. Nothing here is approved work or implemented behavior. Each numbered entry is one independent idea and can be prioritized, refined, or declined on its own.

---

## IDEA-001 — Import Blizzard Auction House snapshots

- **Status:** Collected; not implemented
- **Goal:** Let the backend import Blizzard's published Auction House data as an additional market source, alongside Auctionator exports.
- **Scope:** Use OAuth client credentials in the Spring backend. Read connected-realm auctions for realm-bound items and the regional commodities endpoint for commodity items. Record the source and both fetch time and source update time; preserve idempotent imports.
- **User experience:** A frontend refresh can fetch the newest snapshot published by Blizzard. It cannot force an immediate in-game scan; Blizzard publishes auction data on its own update interval.
- **Feasibility checks:** Confirm the API serves the user's game version and realm. Blizzard's endpoints describe official connected realms, so they may not represent private or otherwise unsupported servers. Compare its item/variant identifiers with Auctionator keys before merging data.
- **References:** [WoW Game Data API](https://community.developer.battle.net/documentation/world-of-warcraft/game-data-apis), [OAuth guide](https://develop.battle.net/documentation/guides/using-oauth)

---

## IDEA-002 — Enrich market items with Blizzard metadata

- **Status:** Implemented
- **Goal:** Improve item names, category labels, and icons in the market UI using Blizzard's static Game Data API.
- **Implemented:** The backend resolves and caches Blizzard item names, item class/subclass labels, and item-media URLs. Locale is configurable with `WOWFLIPPER_BNET_LOCALE`. Snapshot-exported values remain the fallback when credentials or API records are unavailable. Full Auctionator variant keys remain the market identity; Blizzard metadata enriches the base item only.
- **Feasibility checks:** Confirm the configured locale and game region for the target client. Blizzard's static API may not contain items from unsupported/private game versions; the snapshot fallback covers those records. This idea is independent of importing Blizzard auction prices.
- **References:** [Item, item-class, and item-media endpoints](https://community.developer.battle.net/documentation/world-of-warcraft/game-data-apis)

---

## IDEA-003 — Explore profession and crafting flips

- **Status:** Implemented
- **Goal:** Identify items that may be profitable to craft from their required materials.
  - **Implemented:** The crafting page supports a persistent multi-select profession filter and can sync selected professions from Blizzard's static Profession, Skill Tier, and Recipe Game Data endpoints. Complete API recipes are preferred and merged with add-on-captured recipes by profession, output, and reagent signature. API records missing reagent data are excluded from recommendations so a complete matching add-on recipe can serve as fallback. The add-on continues to capture the currently open profession's recipe schematics. Crafting flips compare current reagent Buyouts with the output's seven-day median from before the latest market snapshot.
- **Data limits:** Blizzard API data depends on the configured product namespace and may omit recipe details. API recipe catalogs are fetched on demand for selected professions. Add-on capture still requires opening the profession in WoW and reloading before snapshot sync. Recipes with unresolved market prices, optional/alternative reagents, or ambiguous output variants are omitted rather than presented as reliable flips.
- **References:** [WoW Game Data API](https://community.developer.battle.net/documentation/world-of-warcraft/game-data-apis), [Blizzard API profession endpoints](https://us.forums.blizzard.com/en/blizzard/t/world-of-warcraft-api-patch-notes-20200414/5680), [WoW client recipe schematic API](https://warcraft.wiki.gg/wiki/API:C_TradeSkillUI.GetRecipeSchematic)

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

## IDEA-006 — Add continuous integration checks

- **Status:** Implemented
- **Goal:** Catch backend, frontend, and add-on regressions before changes are merged or published.
- **Implemented:** GitHub Actions verifies backend tests, PostgreSQL integration tests, and the 80% JaCoCo line-coverage gate; frontend frozen-lockfile install, tests, and production build; and add-on Lua 5.1 syntax plus Luacheck. Actions are SHA-pinned, Dependabot checks Actions/Maven/npm weekly, and reports are retained as artifacts for seven days.
- **GitHub setup:** Configure a ruleset for `master` that requires pull requests and the `Required CI checks` status. This repository setting cannot be stored in workflow YAML.

---

## IDEA-007 — Optimize market search and flip queries

- **Status:** Implemented
- **Goal:** Keep browsing and flip pagination responsive as snapshots and price history grow.
- **Scope:** Measure the existing PostgreSQL query plans. Improve substring item-name search with an appropriate index or a revised search strategy. Reduce repeated history-baseline and total calculations in flip queries; evaluate precomputed candidates or keyset pagination if measurements justify them.
- **Implemented:** Added a PostgreSQL trigram index for substring item-name search and snapshot-leading indexes for name ordering and category filters. Added a realm/day-leading covering history index for the seven-day flip baseline. Flip candidates are materialized once per request and page totals are computed from that same set, including when the requested page is empty, so an out-of-range page no longer reruns the baseline and eligibility query. Offset pagination remains in place because no measurement justified changing its semantics.
- **Measurements:** On the bundled snapshot (36,799 items, 153,496 history rows), `EXPLAIN (ANALYZE, BUFFERS)` for `%Copper Ore%` took 1.7 ms and used the trigram index after `ANALYZE` (46.6 ms before statistics were refreshed). For the history baseline, adding 500,000 synthetic older rows for retired items increased the old plan to 204 ms; the new realm/day index reduced it to 84–93 ms. With only the bundled four-day history, the index did not improve the baseline query, which supports the index's purpose as history grows rather than as an immediate speedup on the seed data.
- **Feasibility checks:** Query plans were measured with the bundled full snapshot and an expanded history dataset before adding indexes. Offset pagination remains unchanged because the measurements did not justify changing its semantics.

---

## IDEA-008 — Define snapshot and bundled-data lifecycle

- **Status:** Collected; not implemented
- **Goal:** Control database growth and avoid making every backend release carry development-only market data.
- **Scope:** Decide how many full snapshots and daily history rows to retain, and provide cleanup or archival tooling. Keep the large bundled Auctionator snapshot available as optional seed data without necessarily packaging it in every production artifact.
- **Feasibility checks:** Preserve the latest usable snapshot, required history for flip calculations, and a documented way to seed a new local database without WoW.

---

## IDEA-009 — Make price anomaly detection explainable and configurable

- **Status:** Implemented
- **Goal:** Help users distinguish genuine opportunities from suspicious listings and false positives.
- **Implemented:** Configurable low/high price factors; alerts include the observed and seven-day median prices, both threshold limits, and available history depth. The frontend counts items with insufficient history separately. Users can review/dismiss alert entries in the current browser; review state never changes anomaly exclusions or flip eligibility.
- **Feasibility checks:** Items without the minimum history remain explicitly marked as insufficient evidence and cannot qualify for history-based flip recommendations.

---

## IDEA-010 — Show confidence and liquidity for crafting flips

- **Status:** Implemented
- **Goal:** Make crafting profit estimates more useful for deciding whether a recipe can realistically be executed.
- **Implemented:** Crafting rows show current reagent and output Buyouts, available quantities, the number of crafts supported by the selected reagent listings, snapshot age, and whether the seven-day history is limited, partial, or full. Each estimate exposes the AH fee and net revenue per craft. Historical prices and derived AH revenue are rounded down to whole copper; page guidance explains the assumptions and warns that historical medians do not guarantee sales. Backend and frontend versions are 1.2.0.
- **Known limitation:** Craft capacity is based on the quantities behind the cheapest eligible listing selected for each reagent; additional market supply may be available at a higher price.

---

## IDEA-011 — Group identical items while preserving variants

- **Status:** Implemented
- **Goal:** Reduce duplicate-looking rows in the market without losing Auctionator variant pricing.
- **Scope:** Offer a grouped view by base item ID with expandable variant rows, each retaining its full Auctionator item key, price, and quantity. Keep variant-level item details and history available.
- **Implemented:** Added a paginated market endpoint that groups by base item ID, with each group retaining all variants from the same snapshot. The market defaults to grouped results with expandable variant rows; users can switch to individual variant browsing. Each variant keeps its full Auctionator key and links to its own price history. Group sorting uses the lowest variant price or combined available quantity.
- **Feasibility checks:** Do not merge equipment variants when their item level, stats, or other Auctionator key data can change value.

---

## IDEA-012 — Split frontend routes into feature modules

- **Status:** Collected; not implemented
- **Goal:** Make frontend pages easier to change and review independently.
- **Scope:** Move route-specific loaders, components, and page behavior out of the central router into dashboard, market, item, flip, and crafting feature modules. Keep shared API and UI components reusable.
- **Feasibility checks:** Preserve URL-driven filters and pagination, route error boundaries, and current navigation behavior during the refactor.

---

## IDEA-013 — Add frontend route and synchronization tests

- **Status:** Collected; not implemented
- **Goal:** Cover important user flows, not only isolated shared components and helpers.
- **Scope:** Test route loading, API failures, snapshot synchronization and progress polling, market filters, and flip/crafting pagination using mocked API responses.
- **Feasibility checks:** Keep tests focused on observable behavior and avoid reproducing business logic inside test code.

---

## IDEA-014 — Isolate Auctionator and WoW API compatibility

- **Status:** Implemented
- **Goal:** Make add-on failures easier to diagnose when Auctionator or WoW client APIs change.
- **Scope:** Isolate Auctionator event and database-key calls behind a small compatibility layer, report unsupported capabilities clearly, and test pure export transformations against representative captured fixtures.
- **Implemented:** Added an Auctionator compatibility layer for full-scan events, item-key resolution, and saved-scan access. Unsupported capabilities now produce clear status messages, and exports fail rather than silently omit records when item-key resolution fails. Extracted pure export transformations and added synthetic, account-free fixtures with automated Lua tests. CI checks Lua 5.1 syntax, transformation tests, and Luacheck.
- **Feasibility checks:** Keep fixtures free of account-specific data and avoid depending on live game APIs in automated tests.

---
