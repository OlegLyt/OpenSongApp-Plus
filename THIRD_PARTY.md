# Third-party components and distribution review

OpenSongApp Plus modifies the GPL-3.0 upstream project. Original copyright and license notices are not removed or replaced by the Plus license.

The pinned upstream source includes third-party dependencies declared in `app/build.gradle`, a bundled `app/libs/TarsosDSP-Android-2.4.jar`, ABC notation assets (including `app/src/main/assets/ABC/abcjs-basic-min.js.LICENSE`), fonts, images and audio assets. These remain subject to their own applicable licenses.

- [TarsosDSP upstream](https://github.com/JorenSix/TarsosDSP) is GPL-3.0; the bundled Android 2.4 JAR identifies itself as 2.4-20161208 and contains 132 Java source files, covering the named top-level classes (four package-private classes are in EventList.java). The original release directory is [TarsosDSP 2.4](https://0110.be/releases/TarsosDSP/TarsosDSP-2.4/). Include the JAR and preserve its source and GPL notices; verify the corresponding build scripts as part of release preparation.
- [abcjs](https://github.com/paulrosen/abcjs): the bundled abcjs license notice identifies MIT and copyright Paul Rosen and Gregory Dyke (2009–2023). Preserve the supplied license and copyright notices and verify the matching source revision for modified or minified scripts.
- Google Play services and other Gradle dependencies: verify the applicable version-specific redistribution terms and compatibility with the GPL before public binary distribution.
- Verify licensing of fonts, sounds, pictures and logos, and retain necessary notices. The upstream application's name is used descriptively to identify the origin of this independent modification; no endorsement is implied.

This is an inventory of review items, not a complete third-party license audit. Until the outstanding questions are resolved, publicly distributing a compiled APK should be deferred.

## Confirmed embedded font metadata

- Inconsolata: SIL Open Font License 1.1; copyright 2006 Inconsolata Project Authors.
- Lato: SIL Open Font License 1.1; copyright 2010–2011 tyPoland Łukasz Dziedzic, reserved font name Lato.
- Roboto Mono: Apache License 2.0; copyright 2015 Roboto Mono Project Authors.

These are the licenses declared in the bundled TTF metadata, not a substitute for retaining their full license notices in a public binary distribution.

## Public source versus binary distribution

The original repository explicitly invites forks and improvements. Publishing the Plus patch and build instructions under GPL-3.0 is distinct from distributing an APK containing compiled third-party dependencies and bundled artwork/audio. The Google Play services SDK redistribution terms and GPL compatibility of the embedded SDK components have not been established. See [Google open source notices](https://developers.google.com/android/guides/opensource), [Android SDK terms](https://developer.android.com/studio/terms), and [FSF GPL FAQ on incompatible libraries](https://www.gnu.org/licenses/gpl-faq.html#GPLIncompatibleLibs).

Do not infer approval for the bundled artwork, sound samples, or trademark rights solely from the GPL notice. Public binary releases remain on hold pending confirmation.
