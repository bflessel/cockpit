#!/usr/bin/env bash
set -euo pipefail

repository_root=$(git rev-parse --show-toplevel)
cd "$repository_root"

chmod +x .githooks/*
git config core.hooksPath .githooks

echo "Git hooks enabled (core.hooksPath = $(git config core.hooksPath)):"
for hook in .githooks/*; do echo "  - $(basename "$hook")"; done
echo "To push without verification, as a last resort: git push --no-verify"
