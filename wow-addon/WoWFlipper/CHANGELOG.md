# Addon Change Log

## 1.1.2 — Detect summary-mode scans (2026-12-18)

- Listen for Auctionator summary-mode scans and explain that listing prices require its alternate slower scan mode.
- Clarify in the status window when the user needs to change Auctionator's scan setting.

## 1.1.1 — Preserve full-scan listing prices (2026-12-17)

- Prevent the aggregate saved-database export from replacing an existing full-scan export with individual listing prices.
- Explain when the saved-database fallback is skipped because listing prices are available in the current export.

## 1.1.0 — Export Buyout price levels (2026-12-17)

- Preserve quantities and total Buyout amounts for each unit-price level in full-scan exports, aggregating duplicate price levels.
- Keep bid-only and saved-database exports compatible without inventing listing-level Buyout data.

## 1.0.9 — Show version and remember window position (2026-12-13)

- Show the add-on version in the status window header.
- Save and restore the draggable window position across close, reopen, and game sessions.

## 1.0.8 — Isolate API compatibility and test export transforms (2026-12-13)

- Route Auctionator scan events, item-key resolution, and saved database access through a compatibility layer with explicit unsupported-capability messages.
- Extract scan, saved-scan, and history transformations into a pure Lua module and test it with sanitized Auctionator-shaped fixtures.

## 1.0.7 — Avoid duplicate profession captures (2026-12-09)

- Debounce profession UI events and skip recaptures when a profession's recipes have not changed.

## 1.0.6 — Refresh exports with captured professions (2026-12-09)

- Add newly captured profession data directly to the current saved export and assign it a fresh snapshot ID.
- Give each export a fresh ID even when exporting the same saved Auctionator scan again.

## 1.0.5 — Export profession recipes (2026-12-09)

- Capture recipe outputs and reagent schematics when a profession window is opened and include them in the SavedVariables export.

## 1.0.4 — Export Buyout and next Bid (2026-12-09)

- Include per-item Buyout and next-bid prices from completed Auctionator scans.

## 1.0.3 — Preserve random suffix names (2026-12-09)

- Append Auctionator random-enchantment suffixes when saved-scan exports only resolve the base item name.

## 1.0.2 — Export item icons (2026-12-09)

- Include item icon file IDs in SavedVariables exports when the WoW client provides them.

## 1.0.1 — Item names and current item API (2026-12-09)

- Load item data before export and use the current namespaced APIs for item and category names.

## 1.0.0 — Baseline (2026-12-08)

- Established the Auctionator exporter with saved-scan export, progress UI, variant-preserving item keys, and WoW SavedVariables output.
