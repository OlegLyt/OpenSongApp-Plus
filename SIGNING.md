# Permanent APK signing

OpenSongApp Plus uses the existing permanent RSA-3072 certificate and Actions secrets `ANDROID_KEYSTORE_BASE64` and `ANDROID_KEYSTORE_PASSWORD`. No new key is required. Never commit the private key, passwords, or personal profile data.

## Existing key

Keep the encrypted PKCS#12 backup and password separately. The existing key alias (`opensong-custom`) and certificate subject (`CN=OpenSongApp Custom`) are legacy cryptographic metadata, intentionally unchanged so the same certificate fingerprint is preserved:

`3620478c7b3767fd2064142a8d3238aecb6a50aad06c975583a3b64bec1106c6`

CI checks the certificate fingerprint and non-debuggable Release manifest before publishing the signed APK artifact. To restore existing secrets on a trusted computer, use the original encrypted backup and GitHub CLI with the repository `OlegLyt/OpenSongApp-Plus`.

## Application ID migration

Version 516 uses `com.garethevans.church.opensongtablet.plus`. Android treats it as a new application even with the same signing key. Export and verify the previous profile and data, install Plus alongside the old application, grant access to the shared song folder, restore the profile, and verify functionality before uninstalling the old application. Future versions with the Plus ID and same key can update in place.
