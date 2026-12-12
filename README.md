# WoWFlipper

WoWFlipper is a local market browser and flip analyzer for Auctionator data. A separate WoW addon exports a completed Auctionator scan into SavedVariables. The Spring Boot backend imports that file into PostgreSQL, and the React app displays the market, item history, and potential flips. The web app cannot start a scan inside WoW.

Significant milestones are tracked in separate [Frontend](frontend/CHANGELOG.md), [Backend](backend/CHANGELOG.md), and [Addon](wow-addon/WoWFlipper/CHANGELOG.md) change logs. All start at version 1.0.0 and may receive independent version bumps later. [CHANGELOG.md](CHANGELOG.md) links to the component logs and describes the tracking convention.

## Requirements and executables

- **Java:** JDK 21 or newer. `java.exe` runs the backend; the repository includes the Maven wrapper `backend/mvnw.cmd`, so installing Maven separately is unnecessary.
- **Node.js:** Node 22.22+ is required; Node 26 LTS is recommended. `node.exe` and `npm.cmd` are included with the Node.js installer.
- **pnpm:** This repo pins `pnpm@11.25.0` in `frontend/package.json`. Install it once with `npm.cmd install --global pnpm@11.25.0`.
- **Docker Desktop:** Provides `docker.exe` and `docker compose` for local PostgreSQL and the backend integration tests. Start Docker Desktop before running Compose or tests.
- **PowerShell:** `powershell.exe` runs the local helper scripts on Windows.

Check the installed tools from a new PowerShell window:

```powershell
java.exe -version
node.exe --version
npm.cmd --version
pnpm.cmd --version
docker.exe version
```

In IntelliJ, select the installed Node runtime and `pnpm` under **Settings → Languages & Frameworks → JavaScript Runtime**. IntelliJ does not automatically load the project `.env` file for a Java run configuration.

## Start locally

1. Copy `.env.example` to `.env` the first time only (PowerShell: `Copy-Item .env.example .env`). Set `WOWFLIPPER_DB_PASSWORD`, `WOW_INSTALL_PATH` to the WoW install root, and `WOWFLIPPER_EXPORT_PATH` to `WTF/Account/<account>/SavedVariables/WoWFlipper.lua` inside that install. Keep `.env` private. For Blizzard Game Data, set `WOWFLIPPER_BNET_CLIENT_ID` and `WOWFLIPPER_BNET_CLIENT_SECRET`; configure `WOWFLIPPER_BNET_REGION` as `eu`, `us`, `kr`, or `tw`, `WOWFLIPPER_BNET_PRODUCT` as `forever` (default) or `retail`, and `WOWFLIPPER_BNET_LOCALE` as a supported locale (default `en_US`). API item names and categories fall back to snapshot metadata when unavailable.
2. Start Docker Desktop, then start PostgreSQL from the repository root:

   ```powershell
   docker compose up -d postgres
   docker compose ps
   ```

   For feature-branch schema work, use an isolated database and volume instead of the shared database. From a named feature branch, run `.\db-branch.ps1 -Action up -Port 5433`, then set the printed JDBC URL as `WOWFLIPPER_DB_URL` in the backend IntelliJ run configuration. Stop it with `.\db-branch.ps1 -Action down -Port 5433`; this preserves the branch database. See [Flyway and Feature-Branch Databases](docs/FLYWAY_BRANCH_DATABASES.md) for details.

3. Start the API. `run-local.ps1` loads `.env` before running Flyway and Spring Boot:

   ```powershell
   powershell.exe -NoProfile -ExecutionPolicy Bypass -File ".\run-local.ps1"
   ```

   For IntelliJ, add the same `WOWFLIPPER_DB_URL`, `WOWFLIPPER_DB_USER`, `WOWFLIPPER_DB_PASSWORD`, and `WOWFLIPPER_EXPORT_PATH` values to **Run → Edit Configurations → Environment variables**. Add the Battle.net credentials and `WOWFLIPPER_BNET_PRODUCT` there to use Blizzard data. The API binds to `127.0.0.1:8080`.

### Use the bundled snapshot without WoW

The repository includes the completed full scan from December 9, 2026 at `backend/src/main/resources/snapshots/auctionator-2026-12-09.lua`. On a new machine, point `WOWFLIPPER_EXPORT_PATH` to this file, start PostgreSQL and the backend, then use **Sync snapshot** in the frontend. The snapshot includes the market data and history, so a WoW client is not needed to populate a fresh local database.

4. Install or update the WoW addon. From the repository root, copy it with:

   ```powershell
   powershell.exe -NoProfile -ExecutionPolicy Bypass -File ".\sync-addon.ps1"
   ```

   The script reads `WOW_INSTALL_PATH` from `.env` or the process environment. To override it for one run, pass `-WowInstallPath "E:\Games\World of Warcraft"`. The policy bypass applies only to this PowerShell process. In WoW, use `/reload` to load the updated addon.

5. Start the frontend in another terminal:

   ```powershell
   cd frontend
   pnpm.cmd install
   pnpm.cmd dev
   ```

   Open `http://127.0.0.1:5173`.

## In-game scan and export

Enable Auctionator and WoWFlipper in the AddOns list. The WoWFlipper status window opens on login and shows Auctionator scan and export progress. Use `/wowflipper show`, `/wowflipper hide`, or `/wowflipper` to control the window.

- To capture new prices, run a full Auctionator scan and wait for it to complete.
- To export Auctionator prices already saved for the newest scan day, click **Gespeicherten Scan exportieren** or run `/wowflipper export`.
- Open every profession whose recipes you want to analyze at least once; WoWFlipper captures its recipe schematics and reagent quantities while the profession window is open.
- After scanning/exporting and opening the professions, run `/reload` or log out. WoW writes the SavedVariables file on reload/logout; then use **Snapshot synchronisieren** in the web app.

The manual export preserves Auctionator database keys, including item variants, and exports entries with quantity data for the newest saved Auctionator day. The timestamp reflects that saved day, so the backend can still mark old snapshots stale.

Flip estimates use the median of daily lows from the seven complete days before a snapshot, require at least three history days, subtract a 5% auction-house cut, and require at least 10% ROI. Buyouts below half or above three times that median are flagged and excluded as Buyout options; a separately valid Bid may still qualify. Bids above three times the median are flagged, while low bids are treated as normal. Outlier daily lows are removed from derived price history, but the original snapshot is retained. The latest scan shows anomaly alerts in the frontend.

Crafting flips are available on the **Crafting flips** page. Choose the professions to include; the selection is stored in this browser. Use **Sync Blizzard recipes for selected professions** to load the selected catalog from Blizzard's static Game Data API. Costs use current reagent Buyouts, and resale uses the output item's seven-day median history. The page shows current material/output quantities, snapshot age, history coverage, auction-house fees, and net revenue per craft. Derived amounts are rounded down to whole copper. The number of crafts shown is based on the selected cheapest eligible reagent listings; more supply may exist at higher prices. Historical medians are estimates, not guaranteed sale prices. Complete Blizzard recipes are preferred; add-on recipes remain available as fallback when API data is missing or incomplete. Optional/multiple reagents and missing market prices are not recommended as opportunities. The in-game exporter also captures recipes for the currently opened profession and adds them to the current export; open relevant professions, reload WoW, then synchronize. If no Auctionator export exists yet, export a scan from the add-on first.

Anomaly thresholds are configurable with `WOWFLIPPER_ANOMALY_LOW_PRICE_FACTOR` and `WOWFLIPPER_ANOMALY_HIGH_PRICE_FACTOR` in the backend run configuration. Alerts show observed and reference prices, threshold limits, and history depth. The three-day minimum stays aligned with flip criteria; items with too little history are counted as insufficient evidence. Marking an alert reviewed only hides it in the current browser and never changes flip filtering. See [Price Anomalies and Review](docs/PRICE_ANOMALIES.md).

## Architecture

The backend is a modular monolith. `backend/src/main/java/.../snapshot`, `market`, `flip`, and `crafting` are feature modules; each separates `api` (HTTP), `application` (use cases), `domain` (business rules), and `infrastructure` (database/files). Spring Data JPA provides persistence. Flyway migrations define the schema, and Hibernate validates entity mappings at startup. PostgreSQL configuration lives in `compose.yaml`.

While a snapshot sync is running, the frontend shows the current import phase, progress, and elapsed time. The same live status is available at `http://127.0.0.1:8080/api/snapshots/sync/status`; the backend log records phase changes and item/history write counts.

The frontend is a separate React/TypeScript SPA: route setup and route loaders are in `frontend/src/router.tsx`, API requests in `frontend/src/api/`, and reusable components in `frontend/src/shared/ui/`. The WoW addon lives in `wow-addon/WoWFlipper/` and only writes SavedVariables; the backend imports the file after the game saves it.

`backend/src/test/resources/fixtures/WoWFlipper.lua` is synthetic, account-free test data covering multiple item categories, daily history, and a variant key.

## Troubleshooting and checks

- **`Set WOWFLIPPER_EXPORT_PATH...` (503):** Add the path to the WoWFlipper SavedVariables file to the IntelliJ run configuration, then restart the backend.
- **`WOWFLIPPER_EXPORT must be a Lua table` (422):** No export has been saved yet. Export a scan in WoW and `/reload` before syncing.
- **Database password authentication failed:** IntelliJ must use the same password as the database role. Changing `.env` does not change a PostgreSQL role in an existing volume. To update the existing role without deleting data, run `docker compose exec postgres psql -U wowflipper -d wowflipper`, then use `\password wowflipper` inside `psql` and enter the `.env` password.
- **Flyway migration differs between branches:** Connect the backend to that feature branch's isolated database using `db-branch.ps1`; do not switch branch code against a shared database with branch-only migrations applied. The branch helper's `down` action preserves its data volume.
- **Docker API pipe missing:** Start Docker Desktop and wait for the engine before running `docker compose`.
- **CORS error:** Use the Vite URL `http://127.0.0.1:5173` or `http://localhost:5173`; both local origins are allowed.
- **Item icon missing:** Blizzard API credentials are optional and required for official item media lookup. WoW Forever custom items may not exist in Blizzard's catalog; those keep the letter fallback.

Run checks from the repository root (backend) or `frontend/` (frontend):

```powershell
.\backend\mvnw.cmd -f .\backend\pom.xml clean verify
cd frontend
pnpm.cmd install --frozen-lockfile
pnpm.cmd test
pnpm.cmd build
```

GitHub Actions runs backend verification, frontend tests/build, and Lua 5.1 syntax/Luacheck checks on pull requests and pushes to `master`. Failed runs keep test reports as artifacts for seven days. PostgreSQL integration tests use Testcontainers and need Docker Desktop locally.

Qodana runs separately and uploads its SARIF findings to GitHub Code Scanning. See [Qodana and GitHub Code Scanning](docs/QODANA.md) for what the report upload does and how it differs from a merge-blocking quality gate.

To run the same Qodana Community JVM scan locally with Docker, use `./qodana-local.ps1` from PowerShell at the repository root. Add `-ShowReport` to view the report at `http://localhost:4040`. Generated reports are stored under the ignored `.qodana/` directory.

To block merges on failed checks, configure a GitHub ruleset for `master` requiring pull requests and the `Required CI checks` status. This repository setting is managed in GitHub, not in the workflow files.

API docs are available at `http://127.0.0.1:8080/docs` while the backend is running. Stop the local database with `docker compose down`; this keeps its data volume. Avoid `docker compose down -v` unless you intend to delete that data.
