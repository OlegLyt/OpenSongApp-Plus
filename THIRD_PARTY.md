# Third-party components and distribution review

OpenSongApp Plus modifies the GPL-3.0 upstream project. Original copyright and license notices are not removed or replaced by the Plus license.

The pinned upstream source includes third-party dependencies declared in `app/build.gradle`, a bundled `app/libs/TarsosDSP-Android-2.4.jar`, ABC notation assets (including `app/src/main/assets/ABC/abcjs-basic-min.js.LICENSE`), fonts, images and audio assets. These remain subject to their own applicable licenses.

- [TarsosDSP upstream](https://github.com/JorenSix/TarsosDSP) is GPL-3.0; the exact corresponding source for the bundled Android 2.4 binary must be confirmed before distributing a binary release.
- [abcjs](https://github.com/paulrosen/abcjs): preserve the license and copyright notices supplied with the upstream assets; confirm the matching source revision for modified or minified scripts.
- Google Play services and other Gradle dependencies: verify the applicable version-specific redistribution terms and compatibility with the GPL before public binary distribution.
- Verify licensing of fonts, sounds, pictures and logos, and retain necessary notices. The upstream application's name is used descriptively to identify the origin of this independent modification; no endorsement is implied.

This is an inventory of review items, not a complete third-party license audit. Until the outstanding questions are resolved, publicly distributing a compiled APK should be deferred.
