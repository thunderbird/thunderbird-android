#!/usr/bin/env bash
# Minimum checks for the modules a chunk touched, using the same tasks CI runs.
# Usage: quick-check.sh :module:path [:module:path ...]   (from anywhere inside the repository)
set -euo pipefail

if [ $# -eq 0 ]; then
    echo "usage: $0 :module:path [:module:path ...]" >&2
    exit 2
fi

tasks=()
for module in "$@"; do
    tasks+=("${module}:testsOnCi" "${module}:detektAll" "${module}:spotlessCheck")
done

cd "$(git rev-parse --show-toplevel)"
exec ./gradlew "${tasks[@]}" :quality:konsist:test --continue
