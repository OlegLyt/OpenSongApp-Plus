# Changelog

All listed changes are modifications of OpenSongApp, originally developed by Gareth Evans (upstream revision `5fb7890cdb6c198be08c17f89951db63a29b9687`). Plus 24 uses upstream revision `4d70eb02d7210218ab3f939b557c59429ed5cb59`. Dates are UTC. Plus 29 uses upstream revision `528eac10fd91afe2648e37ac623aa0652fb545a1`.

| Version | Build | Date | Changes |
|---|---:|---|---|
| 7.0.6-plus.43 | 553 | 2026-12-15 | Universal accompaniment for a selected chord on all seven instruments. Add the ACC1 grid and text editor, reusable templates, instrument overrides, fingerpicking, mixed techniques and a piano grand staff with synchronized highlighting. Extend piano sustain and preserve the single-stream Bluetooth start. Earlier STRUM comments no longer drive playback. |
| 7.0.6-plus.42 | 552 | 2026-12-14 | Replace playback on cue display with a single 800 ms silent prefix in the actual Bluetooth audio stream to protect the first attack. Align markers and chord completion with music frames. No prefix on loop repeats or the phone speaker. |
| 7.0.6-plus.41 | 551 | 2026-12-13 | When a rhythm appears in a song or chord popup, briefly stream silence with Bluetooth connected to reduce the risk of a clipped first stroke. Play interrupts preparation without a fixed delay. |
| 7.0.6-plus.40 | 550 | 2026-12-13 | Unify seven instrument chord previews and guitar rhythm playback in a streaming offline engine. Bundle piano, banjo and ukulele recordings and synchronize highlights with playback. Existing songs and strum patterns need no migration. |
| 7.0.6-plus.39 | 549 | 2026-12-13 | Fit guitar popup rhythm symbols to the drawn fretboard width independently of the song strum-size preference, preserving playback and beat grouping. |
| 7.0.6-plus.38 | 548 | 2026-12-13 | Use the same bundled steel-string acoustic guitar recordings for single chords and looping rhythms offline; unify the two playback buttons and strengthen cold-start/highlight-progression instrumented checks. |
| 7.0.6-plus.37 | 547 | 2026-12-13 | Add interactive looping guitar-strum playback from the song rhythm block and a separate play/stop row in the guitar chord popup, using the effective local rhythm, song meter and tempo, with independent one-stroke chord preview and active-stroke highlighting. |
| 7.0.6-plus.36 | 546 | 2026-12-13 | Redesign guitar strum notation with circled numbered beats above the arrows, alternating background by beat, and short upper/lower arrows for bass/treble strokes in either direction; preserve legacy patterns and independent lyric scaling. |
| 7.0.6-plus.35 | 545 | 2026-12-13 | Fix lyric auto-scaling being constrained by the fixed-size guitar strum block; calculate song scale independently of the cue and reserve its display space afterward. |
| 7.0.6-plus.34 | 544 | 2026-12-13 | Unify strumming arrow appearance and spacing between counted and compact modes; keep strum symbol size consistent with the display settings independently of song auto-scaling. |
| 7.0.6-plus.33 | 543 | 2026-12-12 | Add guitar strumming patterns with song-wide, section and fragment markers, compact/counted/hidden display modes, separate size/color preferences, and an insertion dialog in the lyrics editor. |
| 7.0.6-plus.32 | 542 | 2026-12-11 | Add independent bold/italic chord formatting and bold/italic/underline/uppercase heading and chorus formatting controls; retain existing preferences, chord notation and original song text. |
| 7.0.6-plus.31 | 541 | 2026-12-11 | Suppress the redundant post-installation version notice while preserving startup database and song indexing, backup reminders, Google Play Services warnings, moved-song alerts and first-use tutorials. |
| 7.0.6-plus.30 | 540 | 2026-12-11 | Improve updater dialog contrast across all interface themes: use a readable theme accent for the main action and visible determinate and indeterminate download progress. Preserve the update and APK verification flow. |
| 7.0.6-plus.29 | 539 | 2026-12-11 | Rebase on upstream OpenSongApp 7.0.6 (528eac1): integrate upstream crash fixes, dropdown fix and dependency updates; preserve Plus features and the monotonic versionCode. Restore the device-audio chord detection callback omitted by upstream while preserving its foreground-service fix. |
| 7.0.5-plus.28 | 538 | 2026-12-11 | Version-only release for testing the in-app update flow from Plus 27. No functional changes. |
| 7.0.5-plus.27 | 537 | 2026-12-11 | Redesign GitHub-based updating: show installed and available versions, release changes and APK size before consent to download; allow deferral and cancellation, display download and verification progress, retry automatic checks after network failure and continue after granting Android installation permission. Preserve APK integrity, version and signature verification and system installation confirmation. |
| 7.0.5-plus.26 | 536 | 2026-12-07 | Use the configured capo-chord color for the full capo block in song list and toolbar; remove five original-app links from About while retaining attribution and licence. |
| 7.0.5-plus.25 | 535 | 2026-12-07 | Check for updates at startup, provide manual check and automatic update toggle in About, verify the downloaded APK before installation; mirror song toolbar metadata in song list; simplify About attribution notice. |
| 7.0.5-plus.24 | 534 | 2026-12-06 | Rebase on upstream 4d70eb0; integrate expanded section filtering, fix action-name mismatch, preserve legacy Plus toggle and Ukrainian localization; correct active/inactive formatting button styling. |
| 7.0.5-plus.23 | 533 | 2026-12-06 | Independent chord and section heading formatting buttons; contextual Ukrainian song header, navigation hints and settings punctuation corrections. |
| 7.0.5-plus.22 | 532 | 2026-12-06 | Refine Ukrainian set terminology and Display menu; move About attribution below menu links without changing instrument features. |
| 7.0.5-plus.21 | 531 | 2026-12-06 | Match the instrument icon tint exactly to the speaker icon; strum all fretted instruments in physical string order at 20 ms intervals online and offline, with paired mandolin attacks 8 ms apart; piano remains simultaneous. |
| 7.0.5-plus.20 | 530 | 2026-12-06 | Left-align the instrument icon and bold chord title in the existing diagram accent color; center unchanged fingering and piano-note labels in the remaining header area; outline variant arrows and bound native touch feedback to their rounded contours. |
| 7.0.5-plus.19 | 529 | 2026-12-06 | Show a compact theme-tinted instrument icon beside the chord title for all seven instrument selections, with a localized accessibility label. |
| 7.0.5-plus.18 | 528 | 2026-12-06 | Add approximate steel-string sample playback profiles for mandolin and cavaquinho with native instrument-specific fallback; preserve exact voicing pitches. |
| 7.0.5-plus.17 | 527 | 2026-12-06 | Add online sampled guitar, four- and five-string banjo and recorded FreePats tenor ukulele chord previews with instrument-specific offline synthesis fallback; preserve piano, mandolin and cavaquinho behavior. |
| 7.0.5-plus.16 | 526 | 2026-12-06 | Use the score player's ABCJS/FluidR3 acoustic grand piano sound for piano chord previews; decode existing bundled piano samples offline, preserve inversion pitches and stop playback on navigation. String instrument sounds unchanged. |
| 7.0.5-plus.15 | 525 | 2026-12-06 | Instrument-aware chord popup for all seven supported instruments; alternate fretted voicings, adaptive diagrams and distinct synthesized string timbres; preserve piano inversions. |
| 7.0.5-plus.14 | 524 | 2026-12-06 | Piano chord diagrams with labeled keys, chord inversions, navigation and synchronized piano audio for non-guitar instruments; preserve guitar voicings. |
| 7.0.5-plus.13 | 523 | 2026-12-06 | Restore original Google Fonts Developer API catalog mechanism using the project's own restricted API key; retain font preview initial-letter fix and Plus icon. |
| 7.0.5-plus.12 | 522 | 2026-12-06 | Restore dynamic Google Fonts catalog via Developer API when configured, otherwise public website metadata; cache successful catalog for 24 hours and retain offline fallback. |
| 7.0.5-plus.11 | 521 | 2026-12-06 | Restore font browsing without a developer API key using a curated downloadable-font catalog; select first available letter; new Graphite & Amber Plus launcher icon. |
| 7.0.5-plus.10 | 520 | 2026-12-05 | Dedicated link to the OpenSongApp Plus GitHub repository in About, preserving the original project link. |
| 7.0.5-plus.9 | 519 | 2026-12-05 | Unofficial fork and GPL attribution in About; complete source-archive workflow. |
| 7.0.5-plus.8 | 518 | 2026-12-05 | Ukrainian localization editorial revision; preserve legacy Ukrainian set labels; localize remaining drummer controls. |
| 7.0.5-plus.7 | 517 | 2026-12-05 | Capo reminder independent of chord-display mode; cancel stale auto-hide callbacks. |
| 7.0.5-plus.6 | 516 | 2026-12-05 | New Plus branding and application ID; fix Ukrainian language selection. |
| 7.0.5-custom.5 | 515 | 2026-12-05 | Three dark themes; Graphite & Amber default; independently configurable UI theme; Release build. |
| 7.0.5-custom.4 | 514 | 2026-12-05 | Diverse practical guitar fingerings at different fret positions. |
| 7.0.5-custom.3 | 513 | 2026-12-05 | Chord hit testing, contrast, drawing state and navigation. |
| 7.0.5-custom.2 | 512 | 2026-12-05 | Chord tap popup, horizontal diagrams and audio preview; permanent signing. |
| 7.0.5-custom.1 | 511 | 2026-12-05 | Section filter toggle, separate application ID and YouTube sharing startup fix. |

See the Git history for complete changes. Historical Custom builds used a different application ID.

The catalog mechanisms described in the .11 and .12 entries are historical. Plus .13 restores the original dynamic Developer API mechanism and supersedes those earlier catalog approaches. Documentation-only corrections do not constitute a new APK version.

## Testing infrastructure (unreleased, no APK version change)

- Add repeatable static validation, Android Lint comparison, JVM tests and Android emulator tests.
- Require successful test stages before future release builds; enable tests-only execution without permanent signing secrets.
