# OpenSongApp Plus

Private personal extension of [OpenSongApp](https://github.com/thebigg73/OpenSongTablet). Upstream GPL-3.0 source is pinned to commit `5fb7890cdb6c198be08c17f89951db63a29b9687` (7.0.5, build 510). CI applies `patches/OpenSongApp_Plus.patch` and builds a permanently signed Android Release APK. Upstream license is preserved.

## Features

- Toggle filtered song sections using page buttons, gestures or pedals.
- Tap chords for horizontal guitar diagrams, alternate positions and audio preview.
- Graphite & Amber (default), Midnight & Cyan, Charcoal & Sage palettes.
- Independent theme preferences and language selection, including Ukrainian.

## Version history

| Version code | Change |
|---|---|
| 511 | Section toggle and YouTube alias startup fix |
| 512 | Chord popup and permanent signing |
| 513 | Hit testing, contrast, rendering and navigation fixes |
| 514 | Diverse guitar fret positions |
| 515 | Three dark themes and Release builds |
| 516 | Plus name, new Android application ID, Ukrainian language menu fix |

## Build and install

Use the Android APK workflow in [Actions](https://github.com/OlegLyt/OpenSongApp-Plus/actions). Application ID: `com.garethevans.church.opensongtablet.plus`. The new ID means installation as a separate app; export the previous profile, verify backups, grant the new app access to the OpenSong folder, and restore the profile. Do not delete earlier apps before verifying migration.

No personal songs, credentials or profiles are stored in this repository.
