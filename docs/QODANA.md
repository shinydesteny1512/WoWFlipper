# Qodana and GitHub Code Scanning

The [workflow](../.github/workflows/qodana_code_quality.yml) runs JetBrains Qodana and uploads its SARIF to GitHub **Security → Code scanning**. Qodana remains the source of the quality result; SARIF makes findings visible and trackable in GitHub.

The workflow uses the supported, full-SHA-pinned `upload-sarif` v4 action and grants `security-events: write`. It uploads generated reports even when Qodana fails its gate; fork PRs skip upload because they lack the required write token.

## Run locally with Docker

With Docker Desktop running, scan from the repository root:

```powershell
.\qodana-local.ps1
```

The helper uses the CI linter and `qodana.yaml`, stores reports in `.qodana/results/`, and keeps its cache outside the project. To serve the report at `http://localhost:4040` until Ctrl+C:

```powershell
.\qodana-local.ps1 -ShowReport
```

Local scans need no Qodana Cloud token and do not upload findings. `.qodana/` is Git-ignored.

Run this as the final quality check after a feature or fix. Review findings, fix relevant issues, and report relevant unresolved items with their locations and reasons.

## Quality gate versus findings

SARIF upload does **not** by itself make a pull request fail when it contains findings. A Qodana quality gate needs an explicit threshold or failure condition in Qodana configuration, and the Qodana workflow must be required by the GitHub ruleset if it should block merges. `qodana.yaml` currently has its `failureConditions` thresholds commented out, so agree on an acceptable baseline/threshold before enabling one. Avoid setting a threshold blindly: it can fail every run due to existing findings.

For private repositories, GitHub Code Security must be enabled for code-scanning uploads. The workflow also needs the `QODANA_TOKEN` repository secret for Qodana Cloud reporting.
