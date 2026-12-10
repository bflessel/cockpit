# Contributing

## Install the hooks once

```bash
scripts/install-hooks.sh
```

This sets `core.hooksPath` to `.githooks` (shared by every worktree of the clone) and makes the hooks executable. Running it again is harmless.

## What runs on `git push`

The `pre-push` hook looks at the commits being pushed (compared with the remote branch, or with the merge-base against `origin/main` for a new branch) and only verifies what changed:

| Changed files | What runs | Rough duration |
|---|---|---|
| `api/**` | `./mvnw -B -q verify` (unit and integration tests, PostgreSQL and Kafka via Testcontainers) | about 50 s warm, a few minutes the first time (images and dependencies) |
| `web/**` | `npm run lint`, `npx vitest run`, `npm run build` (`npm ci` first if `node_modules` is missing or `package-lock.json` changed) | about 5 s |
| only `*.md`, `deploy/**`, `.github/**` | nothing | |
| anything else, or when the hook cannot tell | everything | about 1 min |

Requirements: Docker running (Docker Desktop with WSL integration, or a native daemon) for the api tests. If Docker is unreachable, the push is rejected with an explicit message.

The hook checks the working tree, so uncommitted changes are included in what gets verified.

`COCKPIT_HOOK_ALL=1 git push` forces the full verification.

## Skipping the hook

```bash
git push --no-verify
```

Reserve it for emergencies: nothing else will run the tests.

## Continuous integration

GitHub Actions (`.github/workflows/build.yml`) only builds the api and the web app on pull requests. Tests, lint and the rest run locally, in the hook above.
