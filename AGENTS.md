# Repository Guidelines

## Project Structure

This repository contains the WoWFlipper Spring Boot backend in `backend/`, the React/TypeScript SPA in `frontend/`, and the optional Auctionator-dependent exporter addon in `wow-addon/WoWFlipper/`. PostgreSQL migrations live under `backend/src/main/resources/db/migration/`; tests mirror their Java packages under `backend/src/test/java/`.

## Development and Checks

- Start PostgreSQL: `docker compose up -d postgres`.
- Run the backend from the repository root: `.\run-local.ps1` (or `backend\mvnw.cmd -f backend\pom.xml spring-boot:run`).
- Run the frontend: `cd frontend; pnpm install; pnpm dev`.
- Sync addon changes to the installed game: `./sync-addon.ps1` (uses `WOW_INSTALL_PATH`; override one run with `-WowInstallPath`).

The backend targets Java 21 and uses layered feature packages (`api`, `application`, `domain`, `infrastructure`). Keep database access out of controllers and keep prices in integer copper. The frontend uses strict TypeScript and shared UI components in `src/shared/ui/`; Node.js 22.22+ and pnpm 11 are required.

Keep implementation work targeted: inspect the affected flow, its direct dependencies, and applicable instructions. Review governing documentation; skip unrelated modules and documents. Limit code-smell fixes to changed code and nearby code directly affected by the change. Keep the final report concise: summarize the change, checks, and unresolved issues.

### Check matrix

| Change | Required checks |
| --- | --- |
| Documentation only | `git diff --check`; skip application tests and Qodana unless code also changed. |
| Backend | Relevant unit tests and `backend\mvnw.cmd -f backend\pom.xml verify` (includes integration tests and the 80% coverage gate). |
| Frontend | Relevant tests with `pnpm test` and `pnpm build` from `frontend/`. |
| Add-on | Lua 5.1 syntax checks, exporter transformation tests, and Luacheck. |
| Cross-component | Combine the checks for each affected component. |

Code changes are not verified by compilation or a build alone; the listed tests must pass. If a required check cannot run or fails, report the change as unverified. Beyond the matrix, run additional suites only when changes cross component boundaries or focused checks cannot cover the behavior.

## Code Quality

Do not use deprecated classes, methods, or APIs when the vendor provides a supported alternative. If no alternative exists, the deprecated API may be used with a nearby `TODO` comment to periodically re-check for a replacement. Resolve relevant IntelliJ inspections and code smells in changed code and directly affected nearby code when safe; suppress an inspection only when it is a justified false positive or intentional exception, with a brief explanation.

As the final quality check for each feature or bug-fix implementation, run local Qodana with `.\qodana-local.ps1`; add `-ShowReport` to open its local report server. Review all findings, fix meaningful and relevant ones, and mention unresolved relevant findings with their file/location and why they remain. Do not ignore findings solely to make the scan clean.

## Backend Unit Tests

Structure backend unit tests with `// given`, `// when`, and `// then` comment blocks. Test business behavior directly; avoid logic in tests, and keep unavoidable test logic minimal. Do not change business code just to make a test pass; change it only to fix a defect or make a justified improvement. Maintain at least 80% meaningful line coverage; do not add tests solely to raise coverage.

## Dependency Version Management

Keep explicitly declared dependency and plugin versions in the `backend/pom.xml` `<properties>` section. Reference them from the relevant Maven declarations (for example, `${springdoc.version}`); use `${revision}` for the project version. Maven must resolve the parent before it can read project properties, so keep the Spring Boot parent version literal in `<parent>`. Continue using the Spring Boot and imported BOM dependency management for versions they already provide, rather than duplicating those versions on dependencies.

## Data and Safety

Snapshot imports must accept only schema version 1 and completed full scans. The SavedVariables reader parses literal tables and must never execute Lua. Keep the importer bound to localhost, preserve variant item keys, and make repeated imports idempotent. Do not commit `.env`, game SavedVariables, credentials, or generated `target/`, `node_modules/`, or `dist/` output.

When adding or changing automation (including scripts, CI workflows, scheduled jobs, or logging around them), inspect its output and logs for accidental disclosure of passwords, tokens, API keys, or other secrets. Mask sensitive values and avoid logging them; include a focused check or test when practical.

Use a branch-specific PostgreSQL Compose project and volume when testing Flyway migrations on a feature branch. Do not run experimental branch migrations against a shared database containing data that must be preserved. Never edit an already-applied migration; add a new uniquely versioned migration for corrections. The helper is `db-branch.ps1`; its `down` action preserves the volume. See `docs/FLYWAY_BRANCH_DATABASES.md`.

## Version Control

Create local commits only after the relevant checks pass and the final diff is reviewed. Before pushing any branch, show the user the exact commit subject and ask for explicit permission to push. Do not push until that permission is granted. Never push directly to `master`.

Before implementing an idea listed in `IDEAS.md`, create and switch to a local branch named `feature/IDEA-<number>` (for example, `feature/IDEA-006`). If that branch already exists, resume it. Do not start the idea implementation on `master`.

Prefix commit subjects for idea work with `Idea-NNN:` followed by a concise imperative summary (for example, `Idea-012: Split frontend routes into feature modules`).

At the end of every implementation, include the exact proposed commit subject in the final response alongside the implementation summary, even when the changes have not been committed yet. For idea work, use the `Idea-NNN: ...` format.

Assign every new idea or task added to the backlog the next sequential `IDEA-NNN` ID. Check both `IDEAS.md` and `archive_idea.md` before assigning; never reuse an ID. Keep the `Next idea ID` marker at the top of `IDEAS.md` accurate, and advance it whenever a new entry is added. Archived entries retain their original IDs.

Keep separate changelogs for the backend, frontend, and add-on. When a change represents a new release for a component, record the version bump and a concise summary in that component's changelog, and update its version metadata. Component versions may advance independently.

Keep `IDEAS.md` limited to ideas that are not yet implemented. Once an idea's implementation is complete on its feature branch, move its complete entry, including scope and implementation notes, to `archive_idea.md` before the final commit. Mark it `Implemented` so the archive and feature become live together when pushed. Do not wait until after the push to archive it.
