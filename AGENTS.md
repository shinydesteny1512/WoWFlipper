# Repository Guidelines

## Project and commands

The repository contains a Spring Boot backend in `backend/`, a React/TypeScript SPA in `frontend/`, and the Auctionator-dependent add-on in `wow-addon/WoWFlipper/`. Migrations are in `backend/src/main/resources/db/migration/`; Java tests mirror their package paths.

- Start PostgreSQL: `docker compose up -d postgres`.
- Run the backend: `./run-local.ps1` or `backend\mvnw.cmd -f backend\pom.xml spring-boot:run`.
- Run the frontend: `cd frontend; pnpm install; pnpm dev`.
- Sync the add-on: `./sync-addon.ps1` (`WOW_INSTALL_PATH` or `-WowInstallPath` selects the game folder).

Backend Java is 21 and uses `api`, `application`, `domain`, and `infrastructure` feature layers. Keep database access out of controllers and prices in integer copper. Frontend TypeScript is strict; shared UI belongs in `frontend/src/shared/ui/`. Use Node.js 22.22+ and pnpm 11.

## Work and verification

1. Read this guide and any more specific `AGENTS.md` in the affected area. Check the current branch and working tree, then inspect the affected flow and its direct dependencies.
2. Keep changes scoped. Fix relevant smells in changed or directly affected code; do not broaden work to unrelated modules.
3. Run the required checks for every changed component:

| Change | Required checks |
| --- | --- |
| Docs only | `git diff --check` |
| Backend | Relevant unit tests, then `backend\mvnw.cmd -f backend\pom.xml verify` (integration tests and 80% coverage gate included) |
| Frontend | `cd frontend; pnpm test; pnpm build` |
| Add-on | Lua 5.1 `luac -p` on changed Lua files, `lua wow-addon/WoWFlipper/tests/ExporterTransformTests.lua`, and Luacheck on changed Lua files |
| Multiple components | Combine the applicable checks above |

Do not treat a build or compilation as a substitute for the listed tests. If a required tool is missing, use the repository's documented CI setup where practical; never silently skip the check or substitute an incompatible toolchain. Report any unavailable or failing check as **unverified**, with its command and reason. Run additional suites only when a change crosses component boundaries or focused checks cannot cover it.

For every feature or bug fix, run `./qodana-local.ps1` as the final quality check; use `-ShowReport` to serve its report. The script has a 15-minute default limit; use `-TimeoutMinutes N` to change it or `0` to disable it. Review findings and fix relevant ones where safe. If Qodana times out or fails, inspect `.qodana/results/` and report the failure and affected stage. Do not repeatedly restart the same failing scan or ignore findings just to get a clean report.

Before finishing, review the complete diff and `git diff --check`. Inspect logs produced by changed automation for accidental secrets; mask sensitive values and do not commit credentials, `.env`, SavedVariables, or generated `target/`, `node_modules/`, or `dist/` output. The `.qodana/` results directory is local-only.

## Code and data rules

- Do not use deprecated APIs when a supported replacement exists. If none exists, add a nearby `TODO` to re-check. Suppress IntelliJ findings only for justified false positives or intentional exceptions, with a brief explanation.
- Backend unit tests describe behavior directly and use `// given`, `// when`, and `// then` blocks. Keep test logic minimal, maintain at least 80% meaningful line coverage, and do not change production code just to satisfy a test.
- Keep explicit dependency and plugin versions in `backend/pom.xml` properties and reference them from declarations. Use `${revision}` for the project version. Keep the Spring Boot parent literal so Maven can resolve it before reading properties; rely on Spring Boot and imported BOM management for versions they already provide.
- Snapshot imports accept only schema version 1 and completed full scans. Parse SavedVariables as literal Lua tables; never execute Lua. Keep the importer bound to localhost, preserve variant item keys, and make repeated imports idempotent.
- For Flyway tests on feature branches, use a branch-specific Compose project and volume via `db-branch.ps1`. Its `down` preserves data. Never run experimental migrations against a shared database with data to preserve or edit an applied migration; add a uniquely versioned correction. See `docs/FLYWAY_BRANCH_DATABASES.md`.

## Ideas, releases, and Git

- Before implementing an entry from `IDEAS.md`, switch to `feature/IDEA-NNN` (for example `feature/IDEA-006`); resume that branch if it exists. Do not implement listed ideas on `master`.
- Assign new backlog work the next sequential `IDEA-NNN`. Check both `IDEAS.md` and `archive_idea.md`, never reuse IDs, and keep the `Next idea ID` marker current.
- Keep `IDEAS.md` to unimplemented work. When an idea is complete on its feature branch, move its full entry and implementation notes to `archive_idea.md`, mark it `Implemented`, and do this before the final commit so it ships with the feature.
- Keep backend, frontend, and add-on changelogs separate. When releasing a component, update its version metadata and changelog; component versions may advance independently.
- Commit only after relevant checks pass and the final diff is reviewed. Idea commit subjects use `Idea-NNN: <imperative summary>`. At the end of every implementation, include the exact proposed commit subject in the final report, even when uncommitted.
- Before pushing, show the exact commit subject and get explicit permission. Never push directly to `master`. Report branch, commit and push status, checks, and unresolved issues concisely.
