# Git Workflow

## Branches and pull requests

`master` is the integration branch. Create a short-lived branch from the latest `master` for each change, for example `feature/crafting-filters` or `fix/snapshot-import`. Keep each branch focused so its review and CI results describe one change clearly.

For schema work, use a branch-specific PostgreSQL database and volume so Flyway migrations from one branch cannot interfere with another. See [Flyway and Feature-Branch Databases](FLYWAY_BRANCH_DATABASES.md) for the helper commands and IntelliJ connection setting.

Open a pull request to merge the branch into `master`. Describe the user-visible or technical change, mention relevant IDEA or issue references, and include screenshots for frontend changes when they help reviewers. Call out configuration, migration, or manual setup requirements.

## Commit messages

The repository history does not establish a strict commit-message format. Use a short imperative summary that explains the change, such as `Add crafting profession filters` or `Fix snapshot import validation`. Keep unrelated edits in separate commits when practical.

## Checks before merging

Run the relevant checks locally and review the diff before opening the pull request:

```powershell
.\backend\mvnw.cmd -f .\backend\pom.xml clean verify
cd frontend
pnpm.cmd install --frozen-lockfile
pnpm.cmd test
pnpm.cmd build
```

The GitHub Actions workflow also checks the add-on's Lua 5.1 syntax and Luacheck rules. On pull requests it runs backend verification (including PostgreSQL integration and the 80% line-coverage gate), frontend tests and build, and add-on checks. The `Required CI checks` job passes only when all three component jobs pass.

Merge only after review is complete and required checks are green. The intended GitHub ruleset for `master` requires pull requests and the `Required CI checks` status; repository administrators must configure that ruleset in GitHub because it cannot be defined in this repository. Do not push directly to `master`.

## Releases and changelogs

Record release-level changes in the relevant component changelog: `backend/CHANGELOG.md`, `frontend/CHANGELOG.md`, or `wow-addon/WoWFlipper/CHANGELOG.md`. Component versions may advance independently. Update `IDEAS.md` when an idea is implemented or its status changes.
