#!/usr/bin/env bash
# Recreate the pinned source in a fresh CI workspace.
set -euo pipefail
root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$root"
pin=528eac10fd91afe2648e37ac623aa0652fb545a1
git clone --branch MaterialApp https://github.com/thebigg73/OpenSongTablet.git upstream
git -C upstream checkout --detach "$pin"
test "$(git -C upstream rev-parse HEAD)" = "$pin"
git -C upstream apply --check "$root/patches/OpenSongApp_Plus.patch"
if [[ "${1:-}" == baseline ]]; then
  git -C upstream worktree add --detach "$root/baseline" "$pin"
fi
git -C upstream apply "$root/patches/OpenSongApp_Plus.patch"
sed -i '/^org.gradle.java.home=/d' upstream/gradle.properties
# Generate the bundled guitar PCM from the pinned and checked-in source bank.
python3 tests/prepare_steel_samples.py
# Preserve the exact input bank and attribution in the corresponding source ZIP.
mkdir -p upstream/PLUS-third-party
cp -a third_party/steel-guitar upstream/PLUS-third-party/
# Build offline instrument PCM and archive both unmodified banks and notices.
python3 -B tests/prepare_music_samples.py
cp -a third_party/music upstream/PLUS-third-party/
