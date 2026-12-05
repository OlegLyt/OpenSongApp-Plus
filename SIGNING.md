# Permanent APK signing

The workflow requires repository Actions secrets `ANDROID_KEYSTORE_BASE64` and `ANDROID_KEYSTORE_PASSWORD`. Never commit a private key or its password. Generate and retain an encrypted PKCS#12 keystore in a secure backup under the owner's control:

```bash
keytool -genkeypair -storetype PKCS12 -keystore opensong-custom.p12 -alias opensong-custom -keyalg RSA -keysize 3072 -validity 10000
```

Choose a strong password when prompted. Keep the encrypted keystore and password backed up separately in a secure location. Use the same keystore for every update. On a trusted computer with GitHub CLI authenticated as repository owner:

```bash
base64 < opensong-custom.p12 | tr -d '\n' | gh secret set ANDROID_KEYSTORE_BASE64 --repo OlegLyt/OpenSongApp-Custom
gh secret set ANDROID_KEYSTORE_PASSWORD --repo OlegLyt/OpenSongApp-Custom
```

The second command prompts privately for the password; do not paste it into chat. The PKCS#12 key uses the same password as the store. Run the workflow after setting both secrets. It signs the APK using the permanent key, verifies the certificate, and uploads the signed output only.

A prior debug-signed installation can only be updated directly if the new APK has the same signing identity. Build 4 used the ephemeral runner debug signing configuration; unless the original signing key is available, back up the app profile and song data before migrating once to the permanent signing key. Do not delete the existing application until backups have been verified.

# custom.2 (512)

- Tap a chord in the performance song view to open the guitar diagram.
- Horizontal strings, vertical frets, pitch names, left-side open/muted symbols, alternate voicings and local audio preview.
- Chord settings include an enable/disable switch. English, Ukrainian and Russian strings provided.
- Previous custom tab toggle and YouTube alias correction retained.
- Guitar model and patch application tested locally. Android build and real-device tap/audio/gesture behavior require verification.
