#!/usr/bin/env bash
# Apply only test sources; production and Gradle configuration remain unchanged.
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"
misplaced=app/src/test/java/com/garethevans/church/opensongtablet/JavaInstrumentedTest.java
replacement=app/src/androidTest/java/com/garethevans/church/opensongtablet/JavaInstrumentedTest.java
test -f "upstream/$misplaced"
test -f "tests/overlay/$replacement"
# The upstream instrumented test was in the JVM source set. Preserve its
# intended checks in the corrected device test rather than disabling it.
rm "upstream/$misplaced"
cp -a tests/overlay/. upstream/
