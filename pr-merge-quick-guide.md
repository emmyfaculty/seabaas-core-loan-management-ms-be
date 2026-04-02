# PR and Merge Quick Guide

Use this as the standard flow from opening a PR to picking up the image tag after merge.

## Before you open the PR

Branch names supported by the workflow:

- `feature/*`
- `bugfix/*`
- `hotfix/*`
- `clients/*`
- `dev`
- `develop`
- `qa`
- `release`

Use a JIRA key in both the commit title and the PR title.

Example:

```text
ABC-123: add repayment validation
```

If the PR is going to `qa`, `release`, or `packaging`, keep the JIRA key in the PR title or PR description. Do not rely on commits alone.

## Merge routes

Most teams will follow this path:

1. `feature/*` or `bugfix/*` into `dev` or `develop`
2. `dev` into `qa`
3. `develop` into `release`

Other supported routes exist, but the source branch still has to match the repository merge policy.

## On the PR

Before merging, check the PR page for these validation jobs:

- `pipeline / ✅ Validation / 🧩 Branch Naming & Merge Policy`
- `pipeline / ✅ Validation / ✅ Validate JIRA Ticket`

Merge only when:

- both validation checks are green
- the required approval is in place
- the target branch is correct

## After merge

Open the repository `Actions` tab and select the latest `CI/CD Pipeline Orchestrator` run for the merge.

The main jobs to check are:

- `🏗️ Build & Push Image`
- `🔐 Pre-Deploy Scans`
- `🚀 Deploy`
- `🧪 Integration Tests`
- `📋 Pipeline Summary`

## Pipeline summary

Open `📋 Pipeline Summary` for the quickest view of the merge result.

That summary shows:

- build status
- scan status
- deploy status
- integration test status
- image tags

## Getting the image tag

To get the image tag for the base environment:

1. open the `CI/CD Pipeline Orchestrator` run
2. open `📋 Pipeline Summary`
3. copy the value under `Image Tags`

If you need to confirm where it came from, open `🏗️ Build & Push Image` and check the job output there as well.

## Final check

The merge is considered complete when:

- the PR validation passed before merge
- the post-merge pipeline completed in `Actions`
- the image tag is visible in `📋 Pipeline Summary`
