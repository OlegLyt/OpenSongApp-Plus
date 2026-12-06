#!/usr/bin/env bash
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"
mkdir -p reports
# Collect both reports even when lint reports inherited errors.
# The init script changes only lint's exit policy; a build/tool failure is fatal.
run_lint() {
  local project="$1"
  (cd "$project"; bash gradlew :app:lintDebug --init-script "$root/tests/lint.init.gradle" --no-daemon --no-configuration-cache --console=plain)
  local report="$project/app/build/reports/lint-results-debug.xml"
  if [[ ! -s "$report" ]]; then
    echo "::error::${project}: lint failed to generate its XML report"
    return 1
  fi
  cp "$report" "reports/lint-${project}.xml"
}
sed -i '/^org.gradle.java.home=/d' baseline/gradle.properties
run_lint baseline
# Baseline build products are no longer needed; retain its reports only.
rm -rf baseline/app/build baseline/build
run_lint upstream
python tests/compare_lint.py --baseline reports/lint-baseline.xml --patched reports/lint-upstream.xml --known-plus tests/known-plus-lint.json --report reports/lint-delta.json
