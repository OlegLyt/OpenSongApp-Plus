# Permanent APK signing

OpenSongApp Plus uses the existing permanent RSA-3072 certificate and Actions secrets `ANDROID_KEYSTORE_BASE64` and `ANDROID_KEYSTORE_PASSWORD`. No new key is required. Never commit the private key, passwords, or personal profile data.

## Existing key

Keep the encrypted PKCS#12 backup and password separately. The existing key alias (`opensong-custom`) and certificate subject (`CN=OpenSongApp Custom`) are legacy cryptographic metadata, intentionally unchanged so the same certificate fingerprint is preserved:

`3620478c7b3767fd2064142a8d3238aecb6a50aad06c975583a3b64bec1106c6`

CI verifies the APK signature, expected certificate SHA-256 fingerprint, application ID and absence of the debuggable flag before uploading the signed Release artifact. It checks exact versionName and versionCode against the patched Gradle configuration. The release job requires the standalone static, JVM, and emulator test stages to pass before signing; see TESTING.md. To restore existing secrets on a trusted computer, use the original encrypted backup and GitHub CLI with the repository `OlegLyt/OpenSongApp-Plus`.

## Application ID migration

Build 516 (7.0.5-plus.6) introduced `com.garethevans.church.opensongtablet.plus`. Android treats it as a new application even with the same signing key. Export and verify the previous profile and data, install Plus alongside the old application, grant access to the shared song folder, restore the profile, and verify functionality before uninstalling the old application. Subsequent Plus versions (including 7.0.5-plus.13, build 523) use the same ID; in-place updates require a compatible signing certificate and non-decreasing versionCode. An APK signed with an unrelated local key cannot update the maintainer-signed installation. See [Android app signing](https://developer.android.com/studio/publish/app-signing).

## Checking a downloaded APK

Compare its SHA-256 checksum with the corresponding release SHA256SUMS.txt, then run Android SDK build-tools `apksigner verify --verbose --print-certs <apk>` and compare the certificate digest above. Use `aapt dump badging <apk>` to check package, version and debuggable status. A valid signature and checksum establish integrity relative to these references, not functional correctness or license clearance.
