# Dependabot

## Why this repository uses it

WoWFlipper depends on GitHub Actions, Maven libraries and plugins, and npm packages. Those dependencies receive bug fixes and security updates over time. Dependabot checks for newer compatible versions and opens pull requests, so updates are visible and can be reviewed instead of silently becoming stale.

## What it monitors

The configuration in [`.github/dependabot.yml`](../.github/dependabot.yml) checks these ecosystems weekly:

- **GitHub Actions** in the repository root, including the SHA-pinned actions used by CI.
- **Maven** in `backend/`.
- **npm** in `frontend/`, including the pnpm lockfile.

Dependabot proposes changes; it does not merge them. Its update pull requests run the same CI checks as other pull requests. The lockfile and dependency declarations should be reviewed together, and updates should be merged only after the relevant checks pass.

## Reviewing an update

1. Read the pull request summary and release notes linked by Dependabot.
2. Check that the change is limited to the intended dependency or ecosystem.
3. Review CI results, especially backend integration tests, frontend tests/build, and add-on checks if workflow dependencies changed.
4. Merge through the normal pull-request process once the required checks pass.

For GitHub Actions, keep references pinned to full commit SHAs as required by the CI security policy. Dependabot can propose newer pinned revisions; review the target action version and its permissions before accepting the update.

If an update cannot be taken yet, leave a short reason on the pull request and revisit it later. Avoid disabling an ecosystem's update schedule to silence a single problematic update.
