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

- **Status:** Partially implemented
- **Goal:** Identify items that may be profitable to craft from their required materials.
- **Implemented:** The crafting page supports a persistent multi-select profession filter; the add-on captures the currently open profession's recipe schematics and reagents, the backend persists them, and crafting flips use current reagent Buyouts plus the output's seven-day median.
- **Still open:** Integrate Blizzard profession/recipe endpoints as a primary source where supported and merge that catalog with the add-on export. The current working path is the add-on source.
- **Data limits:** Add-on recipe capture can only read the profession currently open in the game client. Open each relevant profession and reload WoW before syncing. Recipes with alternative/optional reagents or unresolved market prices are omitted. Ambiguous output variants are excluded rather than mapped to the wrong Auctionator key.
- **References:** [WoW Game Data API](https://community.developer.battle.net/documentation/world-of-warcraft/game-data-apis), [Blizzard API profession endpoints](https://us.forums.blizzard.com/en/blizzard/t/world-of-warcraft-api-patch-notes-20200414/5680), [WoW client recipe schematic API](https://warcraft.wiki.gg/wiki/API:C_TradeSkillUI.GetRecipeSchematic)

---

## IDEA-004 — Add internationalization and translations

- **Status:** Collected; not implemented
- **Goal:** Let users use WoWFlipper in multiple languages.
- **Scope:** Internationalize user-facing frontend text and API error messages, add translation catalogs, and format dates and numbers according to the selected locale.
- **Feasibility checks:** Choose initial locales, decide how the user's locale is selected and persisted, and keep item names and game-provided category labels distinct from WoWFlipper's translated interface text.

---
