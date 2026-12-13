# Dependabot

[Dependabot](../.github/dependabot.yml) checks GitHub Actions, Maven, and frontend npm dependencies weekly. It opens pull requests but does not merge them.

## Review updates

1. Read the summary and linked release notes.
2. Confirm only the intended dependency and lockfile changed.
3. Check relevant CI results, including integration tests where applicable.
4. Merge through the normal pull-request process after checks pass.

Keep GitHub Actions pinned to full commit SHAs; review the target version and permissions. If an update is blocked, explain why on its pull request and revisit it instead of disabling the ecosystem schedule.
