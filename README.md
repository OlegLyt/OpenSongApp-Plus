# OpenSongApp Plus

An unofficial, independently maintained modification of [OpenSongApp](https://github.com/thebigg73/OpenSongTablet), originally developed by **Gareth Evans**. This project is not the official OpenSongApp and is not affiliated with or endorsed by its original developer.

Licensed under [GNU General Public License version 3](LICENSE). Original copyright notices and upstream licensing remain intact. Modifications began on 5 December 2026 (UTC); see [CHANGELOG](CHANGELOG.md) and the Git history.

## Features

Current version: **7.0.6-plus.43 (build 553)**. See [CHANGELOG](CHANGELOG.md) for historical changes. [Release](https://github.com/OlegLyt/OpenSongApp-Plus/releases/tag/v7.0.6-plus.43) · [APK](https://github.com/OlegLyt/OpenSongApp-Plus/releases/download/v7.0.6-plus.43/OpenSongApp-Plus-7.0.6-plus.43.apk)

When Android reports Bluetooth output, each chord or accompaniment preview starts with 800 ms of silence on the same audio track. Highlighting follows the music after this prefix. Loops repeat without a gap. Displaying a cue no longer starts a separate audio stream. Local and unknown routes have no added delay.

The shared offline engine plays chord previews and accompaniment loops for all seven instruments. Piano, steel guitar and both banjos use FluidR3_GM recordings. Ukulele uses FreePats. Mandolin and cavaquinho approximate their timbres with distinct steel guitar profiles. Piano notes sound together, strings follow the physical fingering at 20 ms intervals. The 960 PPQ event model supports tracks, tempo changes, meter, velocity, rests, arpeggios, transposition, loops and symbol markers. A streaming mixer uses a 4 MiB recording cache and follows AudioTrack playback for highlighting. OpenSong XML, text tabs, ABC playback, tuner and external MIDI commands remain unchanged. See [recording credits](THIRD_PARTY.md). Building the banks requires FFmpeg.

- Capo metadata in the song list and toolbar uses the configured capo-chord color, including its brackets.
- GitHub Releases update checks on startup or manually in About: show the installed and available versions, release changes and APK size before downloading. Users can defer updates or cancel a download, follow its progress with high-contrast controls across themes, and continue after granting Android installation permission. The downloaded APK is verified before passing it to the system installer for user confirmation. The redundant post-installation version notice is omitted; important startup warnings remain.
- Song list title metadata follows the performance toolbar (key, capo and optional tempo).
- Toggle filtered song sections or enable/disable filtering using page buttons, gestures or pedals; preserve the legacy Plus toggle.
- Universal accompaniment for a selected chord. Use the grid, text or template library in the lyrics editor. Play a loop from the song or the chord window. See the [Ukrainian guide and examples](README.uk.md#acc1).
- Independent bold/italic chords and bold/italic/underlined/uppercase section headings and chorus lyrics; active format buttons use the theme accent and an outline, inactive buttons have no fill or outline.
- Tap chords to open instrument diagrams with a theme-tinted icon matching the listen speaker and identifying the selected instrument: horizontal diagrams for guitar, ukulele, mandolin, four- and five-string banjo and cavaquinho, with multiple playable fret positions, note labels, open/muted strings and piano diagrams with inversions, note labels and navigation arrows.
- Graphite & Amber (default), Midnight & Cyan and Charcoal & Sage themes; independently configurable UI theme.
- Capo reminder independent of chord display, with optional five-second auto-hide.
- Revised Ukrainian localization, including drummer controls and preservation of legacy Ukrainian set labels.
- Dynamic Google Fonts Developer API catalog, valid initial-letter preview and original Google Play services font downloading.
- Plus launcher icon and dedicated repository link in About, retaining original developer attribution and licence information.
- YouTube sharing startup fix.

## Accompaniment

Select guitar, ukulele, mandolin, four- or five-string banjo, cavaquinho or piano in the existing instrument selector. Tap a pattern to loop on its first applicable chord. Tap a chord to choose the exact shape or inversion. The speaker plays the chord once. The separate play button loops the accompaniment. Stop by pressing it again. The song display can be compact, counted or hidden. Hiding cues keeps playback available from the chord window. The song symbol size is independent of lyric scaling and popup width.

Each pattern is a self-contained OpenSong comment in the lyrics. Put one of these alternatives before the first heading.

```text
;ACC1: all 4/4 @8 D:bass/4 - D U - U:alt D U
```

```text
;ACC1: all 4/4 @8 P/1 L M L H L M L
```

A line immediately after a heading sets that section. A later line changes the current fragment. The closest scope wins. At the same position an instrument-specific line overrides `all`. Adjacent rows can target `guitar`, `ukulele`, `mandolin`, `banjo4`, `banjo5`, `cavaquinho` or `piano`. Use `;ACC1: all OFF` to silence the current passage or `;ACC1: all GLOBAL` to return to the song default. A new named section starts with the song default. Earlier `;STRUM:` lines are ordinary comments. There is no automatic migration.

The grid unit `@8` is an eighth note. Down and up strokes are `D` and `U`. Add a bass or treble prefix, use `(1,2)` to pluck two strings together, `!` for an accent, `X` for percussion, `-` for no new attack, `cut` to release and `R` for a rest. In the universal picking example P is a reference string or piano bass. L, M and H are strings 3, 2 and 1 or lower, middle and upper piano voices. A duration such as `/1` controls the note length independently of the grid. Write both hands as consecutive rows with matching meters and total lengths.

```text
;ACC1: piano.L 4/4 @1 bass/1
;ACC1: piano.R 4/4 @8 R L M L H L M L
```

The score uses the local ABCJS renderer. Its notes and highlights use the same arranged events as the audio engine. For a custom template, keep a copy of the JSON file in the OpenSong Accompaniment folder. Applying a template embeds its full pattern, so only the song is needed on another device. Song-wide automated chord changes, text-tab playback and external MIDI arrangement output remain outside this feature.

## Source and local build instructions

Use the exact Plus release tag and pinned upstream revision. The downloadable matching source ZIP is already patched; do not apply the patch again to that archive. The following procedure instead starts from the Plus repository.

The pinned upstream build configuration declares Gradle Wrapper 9.8.2, Android Gradle Plugin 9.5.3, Kotlin Gradle plugin 2.4.0 (Kotlin stdlib 2.2.10), Kotlin JVM toolchain 17, Java source/target 1.8, compileSdk/targetSdk 37 and minSdk 19 (a configured minimum, not a tested compatibility guarantee). CI uses Temurin JDK 21 and Ubuntu 24.04. Install JDK 21, provision the Java 17 toolchain as required by Gradle, and install Android SDK packages `platform-tools`, `platforms;android-37.0` and `build-tools;37.0.0`.

See the pinned upstream [app build configuration](https://github.com/thebigg73/OpenSongTablet/blob/528eac10fd91afe2648e37ac623aa0652fb545a1/app/build.gradle), [root build configuration](https://github.com/thebigg73/OpenSongTablet/blob/528eac10fd91afe2648e37ac623aa0652fb545a1/build.gradle), [Gradle wrapper](https://github.com/thebigg73/OpenSongTablet/blob/528eac10fd91afe2648e37ac623aa0652fb545a1/gradle/wrapper/gradle-wrapper.properties) and [CI workflow](.github/workflows/android.yml).

```sh
git clone https://github.com/OlegLyt/OpenSongApp-Plus.git
cd OpenSongApp-Plus
git checkout v7.0.6-plus.43
git clone --branch MaterialApp https://github.com/thebigg73/OpenSongTablet.git upstream
git -C upstream checkout 528eac10fd91afe2648e37ac623aa0652fb545a1
git -C upstream apply --check "$PWD/patches/OpenSongApp_Plus.patch"
git -C upstream apply "$PWD/patches/OpenSongApp_Plus.patch"
python3 tests/prepare_steel_samples.py
python3 -B tests/prepare_music_samples.py
cd upstream
sed -i '/^org.gradle.java.home=/d' gradle.properties
```

Choose another release tag if building another published version. Enable the [Web Fonts Developer API](https://developers.google.com/fonts/docs/developer_api) in your own Google Cloud project and restrict your own key to that API. In the upstream directory, add the following property to your private `local.properties` (replace the placeholder with your own key using a local editor):

```properties
GOOGLE_FONTS_API_KEY=<your own API key>
```

Do not commit the key or expose it in logs. The key is embedded in BuildConfig and can be recovered from a distributed APK; API restrictions and quota controls remain important. CI requires a nonempty key and checks that the Developer API returns at least 100 catalog entries before building. A local build without a key does not provide the intended dynamic catalog.

```sh
bash gradlew :app:assembleRelease --no-daemon --console=plain
```

Without private signing configuration, the Release APK is unsigned. Sign your local builds with your own Android signing certificate before installing. Such builds cannot update the maintainer-signed Plus application unless their signing certificate matches. The workflow excludes the maintainer's signing secrets and the injected Plus API key from the source archive. A historical commented key literal inherited from upstream is a separate unresolved review item; its validity has not been checked. These instructions aim to build the corresponding application, not to promise byte-for-byte identical APKs. See [SIGNING.md](SIGNING.md).

## Distribution and verification

The [Actions workflow](.github/workflows/android.yml) runs on changes to patches on main or manual dispatch. Manual dispatch defaults to tests only; select publish_release to request a release build. Documentation-only pushes do not trigger APK assembly. Test-infrastructure changes trigger the standalone testing workflow without release assembly. The entire signing/build job is gated to the owner's main branch and requires a private repository or `PUBLIC_RELEASES_ENABLED=true`. In a public repository that flag also enables automatic GitHub Releases. Existing release tags are not overwritten.

Public APKs have already been released, including [Plus 13](https://github.com/OlegLyt/OpenSongApp-Plus/releases/tag/v7.0.5-plus.13). The flag and successful CI are technical controls, not evidence of redistribution clearance. The outstanding legal conditions and recommended next actions are recorded in [THIRD_PARTY.md](THIRD_PARTY.md); public binary distribution is not established to be fully cleared. Further public binary releases should be deferred pending resolution and maintainer approval of the appropriate remediation.

The workflow archives the patched source before inserting the Google Fonts API key, assembles Release, signs with the permanent maintainer key, verifies signature/certificate fingerprint, application ID and the absence of the debuggable flag, and uploads APK and source artifacts. A new public release includes the signed APK, modified source ZIP and SHA256SUMS.txt, together with release notes generated from the change history. The release job requires the static, JVM and Android emulator test jobs to succeed and verifies the exact versionName and numeric versionCode against the patched configuration. See [GPL-3.0 section 6](https://www.gnu.org/licenses/gpl-3.0.html) for corresponding-source obligations; packaging a source ZIP alone does not establish complete compliance.

## Automated testing

See [TESTING.md](TESTING.md) for test architecture, commands, implemented checks and known limits. The [testing workflow](.github/workflows/testing.yml) runs without permanent signing secrets or the live Fonts key. It checks the pinned patch and resources, compares Android Lint against the pinned original, runs JVM tests and Android instrumentation on an emulator. Successful automation is not proof of complete physical-device compatibility.

## Installing, updating and migration

Android application ID: `com.garethevans.church.opensongtablet.plus`. For an existing maintainer-signed APK, the checksum and release information are available in the corresponding [release](https://github.com/OlegLyt/OpenSongApp-Plus/releases), subject to the unresolved distribution review above. Verify the checksum and signing certificate (see [SIGNING.md](SIGNING.md)). Android allows in-place updates with the same application ID, compatible signing certificate and non-decreasing versionCode. Back up data before updating. In About, enable automatic update checks or select the manual check option. Automatic checking does not download an APK without consent. If an update is deferred, the installed version remains usable. Android still controls installation and its security checks; a valid APK signature does not guarantee that Play Protect will omit a warning.

When migrating from the original or older Custom application, export your profile and verify backups, install Plus alongside the previous application, grant Plus access to the OpenSong folder and restore the profile. Verify songs, settings and functionality before uninstalling the previous application. A different application ID does not migrate private app data automatically. Actual migration must be checked on the target device.

## Issues and contributions

Report issues and request features in [Issues](https://github.com/OlegLyt/OpenSongApp-Plus/issues). Please omit personal songs, credentials, signing keys, and private profiles. Contributions to the covered work are licensed under GPL-3.0. No warranty is provided; see the license.
