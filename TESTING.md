# Testing OpenSongApp Plus

## Scope and architecture

The application is built from the pinned upstream revision and the cumulative Plus patch. Tests must never change the upstream revision, application ID, version or permanent signing key. Test-only changes belong outside the production patch. CI uses unsigned/debug builds for tests and must not receive the permanent signing secrets or live Fonts API key. Release signing and publication remain separate and require successful mandatory checks.

## References

- [Android test command line](https://developer.android.com/studio/test/command-line)
- [Android Lint](https://developer.android.com/studio/write/lint)
- [Android instrumentation testing](https://developer.android.com/training/testing/instrumented-tests)
- [GitHub Actions workflow syntax](https://docs.github.com/en/actions/reference/workflows-and-actions/workflow-syntax)
- [GitHub-hosted runners](https://docs.github.com/en/actions/how-tos/write-workflows/choose-where-workflows-run/choose-the-runner-for-a-job)

## Physical device checks

Verify migration and same-signature upgrade with a backed-up real profile; storage access and song library permissions; actual Google Play Services font download, live catalog, offline recovery; Bluetooth MIDI and pedal connection, mappings, latency and reconnection; audio preview with speaker/headphones and external equipment. Test multiple Android versions, portrait/landscape, and performance mode before declaring broad compatibility. Emulator success does not establish these outcomes.

## Implemented checks

| Layer | Checks |
| --- | --- |
| Static | Exact pinned SHA, patch applicability, XML parsing, Ukrainian translation key completeness and formatting/escape consistency, app ID and version relationship (510 + Plus revision), known secret patterns; compare findings with upstream. |
| Lint | Generate Debug lint XML for the baseline and patched trees; classify inherited, removed and new findings. New error/fatal findings and infrastructure errors block release; warnings are reported. The exact 15 existing Plus 13 MissingTranslation errors for 16 languages outside EN/RU/UK are recorded separately in tests/known-plus-lint.json, based on CI run 1; they are not counted as new regressions. Ukrainian completeness remains mandatory. |
| JVM | Voicings, chord codes, 960 PPQ scheduling, tempo changes, mixed tracks, loops, articulations, transposition, offline render timing, XML, filters, localization, preferences and font catalog checks. |
| Instrumentation | Launch, Ukrainian resources, palette and preferences persistence, read a local OpenSong XML fixture, tap-to-popup and arrow navigation, capo reminder and auto-hide; piano-key geometry, rendered marker placement and piano popup navigation, instrument selection, and the piano Listen button's exact inversion pitches; guitar, ukulele, mandolin and cavaquinho preview routing preserves displayed pitches and cancels when navigating; verify visible instrument icons with exactly the same rendered tint as the speaker and localized labels for all seven selections and default/fallback resolution. The seven instrument previews require actual AudioTrack playback head progress; acoustic fidelity requires listening on an actual device. The original Kotlin package assertion is corrected for Plus; execution depends on Kotlin source-set support. |
| Test infrastructure | Python checks static validation, CI result and lint gates, 251 PCM recordings and attribution. |

The upstream Java unit example did not contain test methods. Its device test was misplaced in the JVM source set and checked the original application ID. The overlay replaces it with device tests and corrects the Kotlin example. The production patch is unchanged.

## Local execution

From a fresh clone of the Plus repository, install the JDK and Android SDK described in README, Python 3, and for instrumented testing an API 35 Android emulator (or an authorized Android device). Do not configure permanent signing secrets for these tests.

```sh
python -m unittest discover -s tests -p 'test_*.py' -v
bash tests/prepare.sh baseline
python tests/check_static.py --upstream upstream --baseline baseline --repo . --report reports/static.json
bash tests/run_lint.sh
bash tests/install_overlay.sh
cd upstream
bash gradlew :app:testDebugUnitTest --no-daemon --no-configuration-cache --console=plain
bash gradlew :app:connectedDebugAndroidTest --no-daemon --no-configuration-cache --console=plain
```

The preparation script requires a fresh checkout with no existing upstream or baseline directory. Test results are in app/build/test-results and app/build/outputs/androidTest-results; lint and static comparison reports are in the Plus repository's reports directory. Do not commit generated files.

## CI and success criteria

The standalone "Test OpenSongApp Plus" workflow runs for relevant pull requests and test infrastructure pushes to main, and can be dispatched manually. The existing release workflow calls the same test workflow for patch changes and when manually dispatched; the manual release input defaults to false. A documentation-only push does not assemble APKs. Debug test assemblies use no permanent signing secrets or live API key. Release signing is not attempted unless all mandatory jobs succeed. The instrumented runner now discovers every Java/Kotlin method in the overlay, executes each in a separately bounded Gradle invocation, and saves individual device logs and XML reports. The runner requires the exact expected test result for each method; a timeout, failure, missing or skipped method blocks release. A result gate requires nonempty reports with no test failures, errors or skips. The release APK is additionally checked against the exact Gradle version and application ID, certificate fingerprint and non-debuggable status.

Gradle dependencies are cached by the test jobs; reports are retained for 14 days. The historical release-only run took about five minutes; estimated test cost varies with runner load/cache and emulator startup, roughly 17–38 standard Linux runner-minutes before release assembly (estimate, not measured). Consult GitHub's runner documentation and current account storage limits. The public repository uses standard hosted runners.

## Known limitations and new tests

The local static comparison found 538 XML files and translations for 1573 of 1573 translatable resources. Lint run 1 observed 461 inherited findings, two removed, 15 existing Plus missing translations outside EN/RU/UK and eight Plus warnings; no production source was changed to resolve out-of-scope translations. An inherited formatting escape discrepancy and an inherited key-shaped literal are reported separately; no new static findings in the assessed tree. Format checks cannot establish linguistic quality. The secret scanner recognizes selected credential formats and can check exact configured values in the release build log; it is not exhaustive and does not establish that arbitrary secrets are absent from all logs or binary files. Never expose secrets in failure messages or fixtures.

The emulator exercises actual production classes, but the local song reader and constructed chord text view do not verify the complete import or display UI flows. Full settings screens (including font preview), real restart/upgrade from a signed APK, external storage, MIDI, Bluetooth, pedals, gestures, audio and live font downloads are not fully covered. Record actual physical-device results separately. For new features, add deterministic tests under tests/overlay/app/src/test or tests/overlay/app/src/androidTest, use synthetic songs and controlled network responses, avoid release keys, and run the complete workflow. Document new tests and known limitations instead of treating unexecuted cases as passed.

## Update mechanism (Plus 27)

The JVM tests cover version ordering, stable release tags, exact release asset selection, checksum parsing, progress percentage bounds and Ukrainian/English release-note selection with skipped-version filtering and compatibility with older release bodies. Device-side fixtures check the Android update preference, localized formatting, contrast of real updater action and progress widgets across all eight interface themes, exact APK/checksum asset selection and release-note filtering/merging with actual Android JSON objects. Tests use no maintainer signing secrets or live release downloads.

The full update transaction still requires physical-device validation: offer an update without downloading before consent, choose Later and continue using the installed app, cancel an in-progress transfer, recover after an interrupted network connection, reject unverified content, grant installation permission and return to the app, confirm installation in the system UI, then verify the version, saved settings and songs after restart. Run this with backed-up real data and two consecutive maintainer-signed releases. Emulator fixture and source-level success alone cannot prove that Google Play Protect will omit a warning.

## Current verification status

The static and CI helper validation is executable locally. Android Lint, JVM and emulator execution must be confirmed from actual GitHub Actions runs; source review alone does not establish a pass.

The startup-alert regression test verifies that an installed update alone does not trigger the information sheet, that an upgrade still requires indexing until successful boot, and that backup, Google Play Services and moved-song alert sources remain available.

### Song text formatting

The Android instrumentation overlay checks the real text formatter and song-line renderer: combined bold and italic styles, underlining and uppercase transformation without modifying original lyrics/spans, unchanged chord notation, independent chorus and heading preferences, and compatibility with legacy bold settings. The tests exercise Android text rendering properties, not visual inspection on a physical phone.

### Guitar strumming (Plus 33)

The deterministic JVM tests cover marker recognition and normalization, preservation of ordinary comments and chord/lyric alignment, effective patterns on section continuations, rhythmic counts, accents and pauses. The device overlay checks the production renderer in compact, counted and hidden modes, preference defaults, filtering and presentation-order changes, unchanged song text, and ChordPro round-trip conversion. Physical-device review should additionally check the editor insertion dialog, settings preview, narrow-screen wrapping and the three display modes in a real song.

### Strum rendering and scaling (Plus 34)

The instrumentation overlay compares stroke glyphs, typeface, color, size and horizontal positions in both count modes at 14, 24 and 36 sp, including narrow layouts. It also exercises the production song layout under repeated manual, width and full auto-scaling changes, checking the effective screen size against an unscaled preview and the space reserved for the rhythm block. Physical-device review should confirm wrapping and readability in the performance and stage screens.

### Lyric-scale independence (Plus 35)

The instrumentation overlay compares the effective size of a lyric in the same song with no cue, hidden metadata, compact rhythm and counted rhythm, using the production 8 sp base font and a measured RelativeLayout test pane. It exercises a short chord table, 24/36 sp rhythm sizes, 8/16 strokes, repeated width changes and manual, width-only and full auto-scaling. The fixed rhythm size and its reserved scroll extent are checked independently.

### Beat groups and partial strums (Plus 36)

Parser tests cover bass and treble directions, legacy B and B!, accents, validation, and written beat grouping. Android bitmap tests compare full/compact rendering, verify alternating backgrounds and circular numbered counts (not subdivisions), and check direction, length and upper/lower placement of strokes. Existing fixed-size and lyric-scale parity checks remain mandatory.

### Guitar strum playback (Plus 37)

The JVM overlay checks exact sample-frame timing for several meters and tempos, physical string order and bass/treble ranges, accent gain, muted strokes, and silent rest-only patterns. The Android overlay checks context at actual rendered chords after section reordering and filtering (including hidden cues and OFF), production cue hit testing and the real guitar popup's separate play/stop row, shared playback ownership, active-stroke highlighting, and cancellation on song replacement, variant changes, ordinary chord preview and popup dismissal. AudioTrack operation on the emulator is not a substitute for listening on a physical device.


### Shared steel guitar samples (Plus 38)

The build validates the checked-in source bank SHA-256, parses the MP3 data without executing JavaScript, and decodes MIDI notes 40–100 with FFmpeg into offline PCM assets (source and attribution retained). JVM tests verify that the same sample provider supplies the one-shot chord and looping strum, physical stroke direction, exact start times and handling of missing samples/cancellation. The emulator checks every bundled note is present and not silent, the native guitar speaker routes to the shared session, playback buttons have matching accessible geometry, tint and background, and the real active stroke advances. Cold audio startup has a bounded 30-second deadline only for the first highlight; starts exceeding the original 8-second threshold are explicitly logged, and session cancellation or failure to advance still fails the test. The previous .37 independent runs failed the same highlight timeout (run 49074277190 attempts 1 and 2, 26/27 each); the .37 main run passed. User verified highlighting on their phone, not the new sampled timbre or buttons. Physical-device listening and visual review remain necessary.

### Fretboard-aligned popup rhythm (Plus 39)

The Android overlay checks that the popup rhythm cells align to the drawn fretboard grid and keep their size when the song strum-size preference changes, while the song renderer still honors that preference. Long patterns preserve stroke order and wrap by whole beats where possible. Physical-device review should verify alignment on different screen sizes.

### Universal accompaniment (Plus 43)

The production marker is now `;ACC1:`. The previous STRUM fixtures use versioned patterns with equivalent timing, stroke directions, hidden/count modes, popup fitting, playback ownership, ordering and conversions. A legacy comment is a negative parser case. No conversion runs.

- JVM checks cover both Am examples, fretted instruments, actual strings for unison pitches, mandolin courses, independent piano hands and notes sharing one onset. They cover exact tick subdivision, note releases, rests, tuplets, extended and slash chords, repeat drift, waveform continuity and the new editor and template placement rules.
- Android checks exercise real XML serialization and reopening in the test cache, seven voicing previews without template files, capo, conversion with ABC and tabs, drawing the active strings/keys, local ABCJS engraving and the first marker from the shared playback engine. The emulator run records Java heap snapshots, arrangement time and first-marker delay under AccPlaybackTest. Heap deltas include the rest of the process and GC. A marker time is not an acoustic latency measurement.
- For physical review, compare speaker and Bluetooth on the same device at 40 and 100 BPM. Check first attack, sustained bass, count, fast stop before music, app rotation, repeated changes of song/voicing and 10 minutes of cycling. Test portrait and landscape, large and small screens, all palette contrasts, offline launch and Drive folder synchronization on a second device. Apply the same template to two songs, change one copy, export/import a backup and open the first song on a device without the library.
- The release archive contains the source banks, generated PCM and test overlay. The unchanged public-release gates in the build workflow validate the manifest, certificate, signing, Google Fonts API and required tests.
