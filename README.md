# WoWFlipper

WoWFlipper is a local market browser and flip analyzer for Auctionator data. A separate WoW addon exports a completed Auctionator scan into SavedVariables. The Spring Boot backend imports that file into PostgreSQL, and the React app displays the market, item history, and potential flips. The web app cannot start a scan inside WoW.

Significant milestones are tracked in separate [Frontend](frontend/CHANGELOG.md), [Backend](backend/CHANGELOG.md), and [Addon](wow-addon/WoWFlipper/CHANGELOG.md) change logs. All start at version 1.0.0 and may receive independent version bumps later. [CHANGELOG.md](CHANGELOG.md) links to the component logs and describes the tracking convention.

## Requirements

- **Java:** JDK 21 or newer. `java.exe` runs the backend; the repository includes the Maven wrapper `backend/mvnw.cmd`, so installing Maven separately is unnecessary.
- **Node.js:** Node 22.22+ is required; Node 26 LTS is recommended. `node.exe` and `npm.cmd` are included with the Node.js installer.
- **pnpm:** This repo pins `pnpm@11.25.0` in `frontend/package.json`. Install it once with `npm.cmd install --global pnpm@11.25.0`.
- **Docker Desktop:** Provides `docker.exe` and `docker compose` for local PostgreSQL and the backend integration tests. Start Docker Desktop before running Compose or tests.
- **PowerShell:** `powershell.exe` runs the local helper scripts on Windows.

Check tools in PowerShell:

```powershell
java.exe -version
node.exe --version
npm.cmd --version
pnpm.cmd --version
docker.exe version
```

In IntelliJ, select Node and pnpm under **Settings → Languages & Frameworks → JavaScript Runtime**. Java run configurations do not load `.env` automatically.

## Start locally

1. Copy `.env.example` to `.env` once. Set the database password, WoW install root, and `WOWFLIPPER_EXPORT_PATH` to `WTF/Account/<account>/SavedVariables/WoWFlipper.lua`. Keep `.env` private. Blizzard metadata is optional; set `WOWFLIPPER_BNET_CLIENT_ID` and `WOWFLIPPER_BNET_CLIENT_SECRET` to enable it. Region defaults to `eu`, product to `forever`, and locale to `en_US`; snapshot metadata is the fallback.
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

The repository includes a completed scan at `backend/src/main/resources/snapshots/auctionator-2026-12-09.lua`. Set `WOWFLIPPER_EXPORT_PATH` to it, start PostgreSQL and the backend, then select **Sync snapshot**. No WoW client is needed to seed a local database.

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

- To capture listing-level prices for the budget planner, enable Auctionator **Settings → Advanced → Use alternate slower scan mode by default**, then run a scan and wait for WoWFlipper's automatic export to finish. Its status window will say **Export complete**. Auctionator's default summary mode only collects aggregate prices.
- The **Export saved data (no listings)** button and `/wowflipper export` export Auctionator's already-saved aggregate data. That export does not contain individual auction listings, so it cannot supply listing-level prices to the budget planner.
- Open every profession whose recipes you want to analyze at least once; WoWFlipper captures its recipe schematics and reagent quantities while the profession window is open.
- After the automatic full-scan export finishes and after opening any professions, run `/reload` or log out. WoW writes the SavedVariables file on reload/logout; then use **Snapshot synchronisieren** in the web app.

Exports preserve Auctionator variant keys and quantities for the newest saved scan day. The timestamp uses that scan day, so old exports can be marked stale.

Flip estimates use the seven-day median low, require at least three history days, subtract a 5% auction-house cut, and require 10% ROI. Suspicious prices are excluded as documented in [Price anomalies](docs/PRICE_ANOMALIES.md); raw snapshots remain available.

Open **Flip Budget Planner** in the main navigation to enter your gold budget and see recommended purchases from the latest scan.

On **Crafting flips**, choose professions and optionally sync their Blizzard recipe catalog. Costs use current reagent Buyouts; resale uses the output's seven-day median. Results show supply, snapshot age, history coverage, fees, and estimated net revenue. Estimates round down to copper and are not guaranteed sales. Complete Blizzard recipes take priority; captured add-on recipes are fallback. Unsupported, ambiguous, or incomplete recipes are omitted. The add-on captures recipes while a profession is open; reload WoW before syncing.

Configure anomaly thresholds with `WOWFLIPPER_ANOMALY_LOW_PRICE_FACTOR` and `WOWFLIPPER_ANOMALY_HIGH_PRICE_FACTOR`. See [Price anomalies](docs/PRICE_ANOMALIES.md) for defaults and review behavior.

## Architecture

The backend is a modular monolith. `backend/src/main/java/.../snapshot`, `market`, `flip`, and `crafting` are feature modules; each separates `api` (HTTP), `application` (use cases), `domain` (business rules), and `infrastructure` (database/files). Spring Data JPA provides persistence. Flyway migrations define the schema, and Hibernate validates entity mappings at startup. PostgreSQL configuration lives in `compose.yaml`.

Snapshot sync progress is shown in the frontend and at `/api/snapshots/sync/status`.

The frontend is a separate React/TypeScript SPA: route setup and route loaders are in `frontend/src/router.tsx`, API requests in `frontend/src/api/`, and reusable components in `frontend/src/shared/ui/`. The WoW addon lives in `wow-addon/WoWFlipper/` and only writes SavedVariables; the backend imports the file after the game saves it.

`backend/src/test/resources/fixtures/WoWFlipper.lua` contains synthetic, account-free test data.

## Troubleshooting and checks

- **`Set WOWFLIPPER_EXPORT_PATH...` (503):** Add the path to the WoWFlipper SavedVariables file to the IntelliJ run configuration, then restart the backend.
- **`WOWFLIPPER_EXPORT must be a Lua table` (422):** No export has been saved yet. Export a scan in WoW and `/reload` before syncing.
- **Database password authentication failed:** IntelliJ must use the same password as the database role. Changing `.env` does not change a PostgreSQL role in an existing volume. To update the existing role without deleting data, run `docker compose exec postgres psql -U wowflipper -d wowflipper`, then use `\password wowflipper` inside `psql` and enter the `.env` password.
- **Flyway migration differs between branches:** Use the branch's isolated database; see [branch database instructions](docs/FLYWAY_BRANCH_DATABASES.md).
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

GitHub Actions checks backend verification, frontend tests/build, and Lua syntax/style. Backend integration tests use Testcontainers and require Docker Desktop locally.

Qodana runs separately and uploads its SARIF findings to GitHub Code Scanning. See [Qodana and GitHub Code Scanning](docs/QODANA.md) for what the report upload does and how it differs from a merge-blocking quality gate.

Run the local Qodana scan with `./qodana-local.ps1`; add `-ShowReport` to view it. See [Qodana details](docs/QODANA.md).

To block merges on failed checks, configure a GitHub ruleset for `master` requiring pull requests and the `Required CI checks` status. This repository setting is managed in GitHub, not in the workflow files.

API docs: `http://127.0.0.1:8080/docs`. Stop PostgreSQL with `docker compose down`; this preserves data. `docker compose down -v` deletes its volume.
