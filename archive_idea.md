# WoWFlipper Implemented Ideas Archive

Ideas are moved here on their feature branch once implementation is complete and before the final commit, so the archive change ships with the implementation. Entries retain their original scope and implementation notes.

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

- **Status:** Implemented
- **Goal:** Make frontend pages easier to change and review independently.
- **Scope:** Move route-specific loaders, components, and page behavior out of the central router into dashboard, market, item, flip, and crafting feature modules. Keep shared API and UI components reusable.
- **Implemented:** Reduced `router.tsx` to route registration. Moved each route's loader and page into its feature module, moved shell/error/loading components into `app/`, and relocated category labels and the shared flip table to reusable modules. URL filters, pagination, route error boundaries, and navigation remain unchanged. Merged in PR #15.
- **Feasibility checks:** Preserve URL-driven filters and pagination, route error boundaries, and current navigation behavior during the refactor.

---

## IDEA-013 — Add frontend route and synchronization tests

- **Status:** Implemented
- **Goal:** Cover important user flows, not only isolated shared components and helpers.
- **Scope:** Test route loading, API failures, snapshot synchronization and progress polling, market filters, and flip/crafting pagination using mocked API responses.
- **Implemented:** Added application-flow tests using the real route loaders and components with mocked API responses. Coverage exercises market filter loading and category clearing, variant item loading, route and root API failures, flip and crafting pagination parameters, snapshot progress polling and view refresh, and failed snapshot synchronization.
- **Feasibility checks:** Tests assert user-visible behavior and API requests without reproducing business rules in test code.

---

## IDEA-014 — Isolate Auctionator and WoW API compatibility

- **Status:** Implemented
- **Goal:** Make add-on failures easier to diagnose when Auctionator or WoW client APIs change.
- **Scope:** Isolate Auctionator event and database-key calls behind a small compatibility layer, report unsupported capabilities clearly, and test pure export transformations against representative captured fixtures.
- **Implemented:** Added an Auctionator compatibility layer for full-scan events, item-key resolution, and saved-scan access. Unsupported capabilities now produce clear status messages, and exports fail rather than silently omit records when item-key resolution fails. Extracted pure export transformations and added synthetic, account-free fixtures with automated Lua tests. CI checks Lua 5.1 syntax, transformation tests, and Luacheck.
- **Feasibility checks:** Keep fixtures free of account-specific data and avoid depending on live game APIs in automated tests.

---

## IDEA-015 — Highlight actionable unusual low prices on Overview

- **Status:** Implemented
- **Goal:** Make unusually cheap listings easy to spot and compare from the Overview dashboard.
- **Scope:** Add a prominent, readable dashboard section for current buyouts flagged as unusually low. Show the item, current buyout, seven-day reference median, relative discount, available quantity, and history depth in a scannable layout consistent with flip opportunities. Estimate potential net resale profit per unit and ROI using the existing auction-house fee and rounding rules, clearly marked as estimates based on historical prices. Link each item to its detail page and provide access to the full result set.
- **Business rules:** Include only current low-buyout anomalies that could represent a purchase below the normal market price. Exclude high buyouts, high bids, and historical-only outliers from this buying view. Label these as suspicious prices to review, not confirmed flips: acknowledging an anomaly does not change its exclusion from normal flip calculations.
- **Implemented:** Added a dedicated paginated endpoint and a high-contrast Overview section showing only current low-buyout anomalies with positive estimated net margin. Results are ranked by after-fee unit profit, then ROI. The dashboard shows the seven-day median discount, net profit per unit, ROI, total listed quantity, and history depth, with clear stale-snapshot and supply caveats.
- **Technical notes:** The cross-route notice remains a diagnostic review for all anomaly types; the new Overview section is the focused buying view. The anomaly endpoint returns only current low-buyout flags, sorted by after-fee unit profit and ROI. Quantity is aggregate supply across variant listings and may not all be available at the lowest price.
- **Feasibility checks:** The existing three-day history minimum and anomaly exclusions remain in force. Potential returns are explicitly estimates, not guaranteed profit.

---

## IDEA-018 — Plan flip recommendations within a gold budget

- **Status:** Implemented
- **Goal:** Recommend a set of affordable flips based on the amount of gold the user is willing to invest.
- **Scope:** Add a UI to enter and retain a manual gold budget. Select eligible opportunities whose combined buyout cost stays within that budget, then show the proposed purchases, invested and remaining gold, and estimated combined net profit after auction-house fees. Optimize the selection for total estimated profit rather than simply showing every individually eligible flip. Keep recommendations advisory; do not place purchases.
- **Business rules:** Apply existing stale-data, anomaly, history, and ROI rules. Base committed budget recommendations on buyouts; bids are uncertain and should not be treated as guaranteed purchases. Present projected profit as an estimate, not guaranteed income.
- **Implemented:** The add-on now exports Buyout quantities and total prices aggregated by unit-price level from completed Auctionator scans. The backend imports and batch-stores those levels without changing schema version 1, then returns one eligible unit per variant under the entered budget. A bounded knapsack planner selects the combination with the highest estimated profit while applying the existing history, age, anomaly, and ROI rules. The Overview dashboard lets users enter their gold budget, remembers it in browser storage, and shows investment, remaining gold, available quantity at the selected price, and estimated net profit.
- **Technical notes:** Saved-database fallback exports do not contain price-level data and are not used to produce budget recommendations. The planner considers up to 750 candidates and bounds its Pareto frontier at 2,000 states for predictable response time; it marks plans when either bound limits the search. Recommendations use one unit per variant and assume the displayed per-unit Buyout is available when the user purchases.
- **Feasibility checks:** Use price-level data from a completed full scan; explain when only aggregate saved-scan data is available. Keep the entered budget local to this single-user installation. Never place purchases automatically.

---

## IDEA-019 — Make CI feedback faster without weakening checks

- **Status:** Implemented
- **Goal:** Reduce duplicate and irrelevant GitHub Actions work while retaining the checks needed to safely merge code.
- **Scope:** Run Qodana once per pull-request revision instead of on both feature-branch pushes and pull-request events. Use changed-file analysis for pull requests, while retaining full scans on `master` and manual runs. Detect changed components and skip unaffected backend, frontend, or add-on jobs; use a lightweight documentation check for docs-only changes. Keep an always-present aggregate required-check job that passes only when every applicable job succeeds.
- **Implemented:** Qodana now runs on Java-changing pull requests, `master` pushes, and manual dispatches, with PR mode enabled and outdated same-branch runs canceled. CI classifies PR changes through the GitHub API, runs only affected component jobs, checks whitespace for docs-only changes, and keeps the required aggregate status successful only when every selected job passes. Non-PR runs continue to execute every component check. The IDEA-019 PR CI run passed the backend, frontend, add-on, and required aggregate jobs.
- **Quality rules:** Preserve backend integration tests and the JaCoCo coverage gate, frontend tests and build, and add-on syntax/tests/lint whenever their component changes. Changes to CI configuration or shared build configuration must still trigger the relevant full checks.
- **Technical notes:** Before implementation, Qodana ran on both `pull_request` and feature-branch pushes; the same Idea-012 commit ran both scans, taking 3:15 and 3:02. Pull-request Qodana used `pr-mode: false`, so it scanned beyond changed files. The docs-only Idea-018 PR still ran every CI component and took 1:03 (backend 54 s, frontend 29 s, add-on 12 s). CI already ran its component jobs in parallel and cached Maven/pnpm dependencies, so splitting the frontend job further was unlikely to shorten the critical path.
- **Feasibility checks:** Component selection runs inside the workflow so required status checks do not remain pending. The aggregate check accounts for intentionally skipped jobs. Qodana skips docs-only changes to avoid empty-diff analysis failures and retains a manual full-scan option. Further caching or parallelism should be based on measured results.

---

## IDEA-021 — Move the Flip Budget Planner to its own tab

- **Status:** Implemented
- **Scope:** Move the Flip Budget Planner from Overview to a dedicated page accessible through a “Flip Budget Planner” tab in the main navigation. Keep the existing budget input, recommendations, and item icons.
- **Implemented:** The main navigation links to `/budget-planner`. The standalone page reuses the planner and its saved budget, and explains how to sync a first scan if no snapshot is available.
