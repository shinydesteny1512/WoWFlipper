# Repository Guidelines

## Project Structure

This repository contains the WoWFlipper Spring Boot backend in `backend/`, the React/TypeScript SPA in `frontend/`, and the optional Auctionator-dependent exporter addon in `wow-addon/WoWFlipper/`. PostgreSQL migrations live under `backend/src/main/resources/db/migration/`; tests mirror their Java packages under `backend/src/test/java/`.

## Development and Checks

- Start PostgreSQL: `docker compose up -d postgres`.
- Run the backend from the repository root: `.\run-local.ps1` (or `backend\mvnw.cmd -f backend\pom.xml spring-boot:run`).
- Run backend tests and enforce the JaCoCo coverage gate: `backend\mvnw.cmd -f backend\pom.xml verify` (minimum 80% line coverage; report at `backend/target/site/jacoco/index.html`).
- Run the frontend: `cd frontend; pnpm install; pnpm dev`.
- Check the frontend: `pnpm test` and `pnpm build` from `frontend/`.
- Sync addon changes to the installed game: `./sync-addon.ps1` (uses `WOW_INSTALL_PATH`; override one run with `-WowInstallPath`).

The backend targets Java 21 and uses layered feature packages (`api`, `application`, `domain`, `infrastructure`). Keep database access out of controllers and keep prices in integer copper. The frontend uses strict TypeScript and shared UI components in `src/shared/ui/`; Node.js 22.22+ and pnpm 11 are required.

Keep implementation work targeted: inspect the affected flow, its direct dependencies, and applicable repository instructions. Review documentation when it governs or explains the changed behavior; do not audit unrelated modules or documents unless requested or needed to resolve a dependency. Limit code-smell fixes to changed code and nearby code directly affected by the change.

Run checks for the components affected by the change: backend changes require relevant unit tests and `mvn verify`; frontend changes require relevant tests and a build; add-on changes require the applicable Lua checks. Run broader suites only when changes cross component boundaries or focused checks cannot cover the behavior. Keep the final report concise: summarize the change, checks, and unresolved issues without narrating routine investigation steps.

## Code Quality

Do not use deprecated classes, methods, or APIs when the vendor provides a supported alternative. If no alternative exists, the deprecated API may be used with a nearby `TODO` comment to periodically re-check for a replacement. Resolve relevant IntelliJ inspections and code smells in changed code and directly affected nearby code when safe; suppress an inspection only when it is a justified false positive or intentional exception, with a brief explanation.

As the final quality check for each feature or bug-fix implementation, run local Qodana with `.\qodana-local.ps1`; add `-ShowReport` to open its local report server. Review all findings, fix meaningful and relevant ones, and mention unresolved relevant findings with their file/location and why they remain. Do not ignore findings solely to make the scan clean.

## Backend Unit Tests

Every code change must be confirmed by successfully executed, relevant unit tests before it is considered complete. Compilation, test compilation, or a frontend build alone does not count as passing unit tests. If the relevant tests cannot be run or do not pass, clearly report the change as unverified. Structure backend unit tests with `// given`, `// when`, and `// then` comment blocks so setup, execution, and assertions are easy to distinguish. Test business behavior directly; avoid adding logic to tests. If test logic is unavoidable, keep it minimal and explain the exception. Do not change business code just to make a test pass; change it only to fix a defect revealed by a failing test or to make a justified business improvement. Maintain at least 80% line coverage with meaningful tests that verify behavior, not tests written solely to raise coverage.

## Dependency Version Management

Keep explicitly declared dependency and plugin versions in the `backend/pom.xml` `<properties>` section. Reference them from the relevant Maven declarations (for example, `${springdoc.version}`); use `${revision}` for the project version. Maven must resolve the parent before it can read project properties, so keep the Spring Boot parent version literal in `<parent>`. Continue using the Spring Boot and imported BOM dependency management for versions they already provide, rather than duplicating those versions on dependencies.

## Data and Safety

Snapshot imports must accept only schema version 1 and completed full scans. The SavedVariables reader parses literal tables and must never execute Lua. Keep the importer bound to localhost, preserve variant item keys, and make repeated imports idempotent. Do not commit `.env`, game SavedVariables, credentials, or generated `target/`, `node_modules/`, or `dist/` output.

When adding or changing automation (including scripts, CI workflows, scheduled jobs, or logging around them), inspect its output and logs for accidental disclosure of passwords, tokens, API keys, or other secrets. Mask sensitive values and avoid logging them; include a focused check or test when practical.

Use a branch-specific PostgreSQL Compose project and volume when testing Flyway migrations on a feature branch. Do not run experimental branch migrations against a shared database containing data that must be preserved. Never edit an already-applied migration; add a new uniquely versioned migration for corrections. The helper is `db-branch.ps1`; its `down` action preserves the volume. See `docs/FLYWAY_BRANCH_DATABASES.md`.

## Version Control

Never push to an online repository. Local commits are also prohibited for now; leave changes uncommitted in the workspace.

Before implementing an idea listed in `IDEAS.md`, create and switch to a local branch named `feature/IDEA-<number>` (for example, `feature/IDEA-006`). If that branch already exists, resume it. Do not start the idea implementation on `master`.

Keep separate changelogs for the backend, frontend, and add-on. When a change represents a new release for a component, record the version bump and a concise summary in that component's changelog, and update its version metadata. Component versions may advance independently.
