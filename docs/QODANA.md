# Qodana and GitHub Code Scanning

The [`qodana_code_quality.yml`](../.github/workflows/qodana_code_quality.yml) workflow runs JetBrains Qodana. Qodana performs the inspections and creates the report; GitHub's `upload-sarif` action sends that SARIF report to the repository's **Security → Code scanning** results.

## Why upload SARIF

Without the upload step, Qodana findings are available through the Qodana workflow/reporting experience. Uploading SARIF also makes findings visible as GitHub code-scanning alerts and can associate them with pull requests. The workflow retains Qodana's own quality check as the source of the Qodana result; SARIF upload is for displaying and tracking findings in GitHub.

The JetBrains example uses `github/codeql-action/upload-sarif@v2`, but that major version is retired. This repository uses the supported v4 action pinned to a full commit SHA. The job grants `security-events: write`, which GitHub requires to publish code-scanning results. The Qodana action still has its other permissions because it posts pull-request comments and checks.

The workflow uploads the report only if Qodana generated it. Upload is allowed to run even when Qodana reports a quality-gate failure, so findings can still be published for inspection. SARIF upload is skipped for pull requests from forks because those runs do not have the write token required to publish code-scanning results.

## Run locally with Docker

Docker Desktop must be running. From the repository root, run:

```powershell
.\qodana-local.ps1
```

The helper uses the same `jetbrains/qodana-jvm-community:2026.3` linter and `qodana.yaml` configuration as CI, saves the SARIF and HTML report under `.qodana/results/`, and exits when the scan completes. It keeps Qodana's reusable cache under your Windows user cache, outside the project tree. To serve the report at `http://localhost:4040` until you stop the process with Ctrl+C, use:

```powershell
.\qodana-local.ps1 -ShowReport
```

The `.qodana/` output is ignored by Git. The Community linter can generate a local report without a Qodana Cloud token; a token is only needed for Cloud reporting. Local scans do not upload findings to GitHub Code Scanning.

Run this scan as the last quality check after implementing a feature or fix. Review the findings, address meaningful ones related to the change, and report any relevant unresolved findings with their locations and reason for leaving them.

## Quality gate versus findings

SARIF upload does **not** by itself make a pull request fail when it contains findings. A Qodana quality gate needs an explicit threshold or failure condition in Qodana configuration, and the Qodana workflow must be required by the GitHub ruleset if it should block merges. `qodana.yaml` currently has its `failureConditions` thresholds commented out, so agree on an acceptable baseline/threshold before enabling one. Avoid setting a threshold blindly: it can fail every run due to existing findings.

For private repositories, GitHub Code Security must be enabled for code-scanning uploads. The workflow also needs the `QODANA_TOKEN` repository secret for Qodana Cloud reporting.
