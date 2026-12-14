# Git Workflow

## Branches and pull requests

`master` is the integration branch. Create a short-lived branch from the latest `master` for each change, for example `feature/crafting-filters` or `fix/snapshot-import`. Keep each branch focused so its review and CI results describe one change clearly.

For schema work, use a branch-specific PostgreSQL database and volume so Flyway migrations from one branch cannot interfere with another. See [Flyway and Feature-Branch Databases](FLYWAY_BRANCH_DATABASES.md) for the helper commands and IntelliJ connection setting.

Open a pull request to merge the branch into `master`. Describe the user-visible or technical change, mention relevant IDEA or issue references, and include screenshots for frontend changes when they help reviewers. Call out configuration, migration, or manual setup requirements.

## Commit messages

Prefix commit subjects for idea work with `Idea-NNN:` followed by a concise imperative summary, for example `Idea-012: Split frontend routes into feature modules`. For other changes, use a short imperative summary. Keep unrelated edits in separate commits when practical.

Create local commits after the relevant checks pass and the final diff is reviewed. Before pushing a branch, show the user the exact commit subject and ask for explicit permission. Push only after that permission is granted, and never push directly to `master`.

## Checks before merging

Run the relevant checks locally and review the diff before opening the pull request:

```powershell
.\backend\mvnw.cmd -f .\backend\pom.xml clean verify
cd frontend
pnpm.cmd install --frozen-lockfile
pnpm.cmd test
pnpm.cmd build
```

The GitHub Actions workflow selects backend, frontend, and add-on checks from the files changed in a pull request. Documentation-only pull requests run a whitespace check. Pushes to `master` and manual CI runs execute all three component jobs. Backend verification includes PostgreSQL integration tests and the 80% line-coverage gate; frontend checks run tests and a build; add-on checks cover Lua 5.1 syntax, transformation tests, and Luacheck. The always-present `Required CI checks` job passes only when every applicable job passes.

Qodana runs once for relevant Java changes in a pull request using changed-file analysis, and performs a full scan on relevant pushes to `master` or when started manually. New commits cancel outdated scans for the same pull request or branch.

Merge only after review is complete and required checks are green. The intended GitHub ruleset for `master` requires pull requests and the `Required CI checks` status; repository administrators must configure that ruleset in GitHub because it cannot be defined in this repository. Do not push directly to `master`.

## Releases and changelogs

Record release-level changes in the relevant component changelog: `backend/CHANGELOG.md`, `frontend/CHANGELOG.md`, or `wow-addon/WoWFlipper/CHANGELOG.md`. Component versions may advance independently. Update `IDEAS.md` when an idea is implemented or its status changes.
