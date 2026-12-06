# OpenSongApp Plus

An unofficial, independently maintained modification of [OpenSongApp](https://github.com/thebigg73/OpenSongTablet), originally developed by **Gareth Evans**. This project is not the official OpenSongApp and is not affiliated with or endorsed by its original developer.

Licensed under [GNU General Public License version 3](LICENSE). Original copyright notices and upstream licensing remain intact. Modifications began on 5 December 2026 (UTC); see [CHANGELOG](CHANGELOG.md) and the Git history.

## Features

- Toggle filtered song sections using page buttons, gestures or pedals.
- Tap chords to view guitar fingerings at different fret positions and listen to them.
- Graphite & Amber (default), Midnight & Cyan and Charcoal & Sage themes.
- Independent capo reminder and five-second optional auto-hide.
- Revised Ukrainian localization.

## Source and reproducible build instructions

This repository contains the modifications as a cumulative patch against the upstream revision `5fb7890cdb6c198be08c17f89951db63a29b9687` (7.0.5, build 510). Upstream source is available at the link above. All modifications are under GPL-3.0; obtain the exact upstream revision and apply the corresponding patch from the desired Plus release tag.

Install JDK 21 and Android SDK platform and build tools 37.0.0, then run:

```sh
git clone https://github.com/thebigg73/OpenSongTablet.git upstream
git -C upstream checkout 5fb7890cdb6c198be08c17f89951db63a29b9687
git -C upstream apply --check "$PWD/patches/OpenSongApp_Plus.patch"
git -C upstream apply "$PWD/patches/OpenSongApp_Plus.patch"
cd upstream
sed -i '/^org.gradle.java.home=/d' gradle.properties
bash gradlew :app:assembleRelease --no-daemon --console=plain
```

An unsigned APK is produced without a private signing key. Sign your own builds with your own Android signing certificate before installing. The maintainer's private signing key is not part of the source. See [SIGNING.md](SIGNING.md).

## Distribution

The [Actions](https://github.com/OlegLyt/OpenSongApp-Plus/actions) workflow builds the application from the owner's main branch. Private builds remain available. Public builds and automatic GitHub Releases require the repository variable `PUBLIC_RELEASES_ENABLED=true`, which must remain unset until third-party redistribution clearance is documented. Each public release then includes the signed APK, exact modified source archive, and SHA-256 checksums. For each publicly distributed binary, corresponding source must be made available as required by GPL-3.0 section 6, including the exact modifications and build instructions. Third-party components retain their respective licenses; see [THIRD_PARTY.md](THIRD_PARTY.md).

## Installing and migration

Android application ID: `com.garethevans.church.opensongtablet.plus`. When migrating from the original or older Custom application, export your profile, verify backups, grant Plus access to the OpenSong folder and restore the profile. Do not delete the previous application before verifying migration. Official maintainer-signed Plus releases with the same application ID and signing certificate can update in place.

## Issues and contributions

Report issues and request features in [Issues](https://github.com/OlegLyt/OpenSongApp-Plus/issues). Please omit personal songs, credentials, signing keys, and private profiles. Contributions to the covered work are licensed under GPL-3.0. No warranty is provided; see the license.
