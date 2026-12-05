# OpenSongApp Custom

Private development of custom features for [OpenSongApp](https://github.com/thebigg73/OpenSongTablet). Upstream GPL-3.0 source is pinned at commit `5fb7890cdb6c198be08c17f89951db63a29b9687` (7.0.5, build 510). The patch contains all custom changes; CI checks out that exact upstream revision, applies the patch, and builds an Android debug APK with a distinct application ID. The upstream license is preserved in the checked-out sources.

## Custom feature

`togglefiltershow` toggles the existing section filtering display option, then refreshes song rendering. Available for page buttons, gestures and pedals. English, Ukrainian and Russian labels are provided.

## Build

Use the Android APK workflow in Actions. The APK will be available as a workflow artifact if compilation succeeds. Test the custom application with a separate copy of the song folder first. No personal songs, credentials or profiles are stored in this repository.
