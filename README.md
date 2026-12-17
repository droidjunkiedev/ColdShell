# ColdShell (`v1.0.1`)

**ColdShell** (formerly *Android Multi Tool*) by **DroidJunkie** is a self-contained, zero-cloud Android privacy, diagnostics, and **Built-In Wireless ADB (`UID 2000`)** workbench. Built in Kotlin and Jetpack Compose (Material 3), ColdShell keeps every file, receipt, 2FA seed, and diagnostic log strictly on-device with zero analytics, zero cloud telemetry, and zero third-party shell managers required.

---

## Architecture — 4 Focused Tabs

| Tab | Purpose | Key Capabilities |
| --- | --- | --- |
| **Command** | Action-first home launcher | Global natural-language search (`EXIF`, `0.75x`, `DNS`, `YouTube`, inline math/OBD-II), Unified Device & Privilege Pill, on-demand Wireless ADB Connect drawer, 4 Quick Toggles, One-Tap Goal Bundles with Dry-Run preview, and 4 Pinned Favorites |
| **Daily & Field** | Everyday privacy & personal toolkit | **Media Scrubber & `.djproof` Notary** (EXIF/GPS strip, redaction, Ed25519 signing), **CleanLink & Offline QR**, **Privacy, 2FA & Crypto** (RFC 6238 TOTP, password/seed generator, AES/stego), **Receipts & Docs** (offline ML Kit OCR + PDF/media reader), **Alert & Clip Catcher**, **Intervals & Bench**, **Pocket Field Tools**, and **Torch & Beacon** |
| **System & Lab** | Non-root `UID 2000`, diagnostics & root | **6-Deck Built-In Wireless ADB Command Console** (UI/Display with 15s DPI guard, Smart OEM Debloater, Battery/Doze/AppOps, Private DNS & Privacy, Live `logcat`/`dumpsys`/Shell Macros, and Feature Flags & `DeviceConfig` Explorer), **Hardware/Radio/OBD-II Diagnostics**, and **Root/Kernel/OTG Rescue** (FOSS build) |
| **Security** | Vault lock, backup & customization | Biometric / PIN / **Duress Decoy PIN**, dynamic `FLAG_SECURE` control, **App Signing Self-Integrity** SHA-256 verification, **AES-256-GCM `.amtbackup`** encrypted export/restore, Theme/RGB/Monochrome customization, and Flight Recorder crash diagnostics |

---

## Privacy, Wireless ADB & BYOF Design

- **Zero-Cloud Privacy Hardening:** `android:allowBackup="false"`, `android:fullBackupContent="false"`, `usesCleartextTraffic="false"`, and `ACCESS_NETWORK_STATE` stripped. All user records live inside private `filesDir` and local Room SQLite (`AMT_VAULT_DB`), with portable **AES-256-GCM + PBKDF2-HMAC-SHA256** `.amtbackup` archives.
- **Standalone Built-In Wireless ADB (`UID 2000`):** Pure-JVM loopback (`127.0.0.1`) TLS socket and persistent interactive `shell:` engine with silent `NsdManager` discovery and fast loopback port fallback triggered only on explicit user tap. Zero external shell manager dependencies and zero bundled native `adb` ELF binaries.
- **Automatic Before-Value Snapshots:** Before running `settings put`, `cmd appops set`, or `cmd device_config put` commands, ColdShell automatically captures the previous value locally so **Revert** restores your exact prior state.
- **Bring-Your-Own-Files (BYOF) & Play Hygiene:** Zero pre-packaged `magiskboot`, `fastboot`, `adb` binaries, kernel images, or flashable ZIPs in `assets/` or `jniLibs/`. `QUERY_ALL_PACKAGES` and `REQUEST_INSTALL_PACKAGES` are omitted from `AndroidManifest.xml`.
- **GrapheneOS & Hardened Kernel Ready:** Automatically detects GrapheneOS and gracefully renders `Kernel Protected` / `Hardened` / `Sensor Not Present` badges when `sysfs` or `procfs` nodes are restricted.

---

## Screenshots

| Command Center | Daily & Field | System & Lab | Security & Vault |
| :---: | :---: | :---: | :---: |
| ![Command Center](screenshots/command.png) | ![Daily & Field](screenshots/daily_field.png) | ![System & Lab](screenshots/system_lab.png) | ![Security & Vault](screenshots/security.png) |

---

## Installation

### Option 1: Obtainium (Recommended for Automatic FOSS Updates)
1. Open **Obtainium** and tap **Add App**.
2. Enter the repository URL: `https://github.com/DroidJunkie/ColdShell`
3. Obtainium automatically tracks `ColdShell-v*-arm64.apk` releases from GitHub Releases.

### Option 2: Direct GitHub APK Release & Signature Verification
1. Download `ColdShell-v1.0.1-arm64.apk` from the [GitHub Releases](https://github.com/DroidJunkie/ColdShell/releases) page.
2. Verify the APK signing certificate SHA-256 digest before installing:

```bash
apksigner verify --print-certs ColdShell-v1.0.1-arm64.apk
```

3. After installing, open **Security → App Signing Self-Integrity** inside ColdShell to confirm the live runtime SHA-256 digest and `Release Signed` badge match the published release fingerprint.

---

## Building from Source

ColdShell ships with two Gradle distribution flavors (`foss` and `play`) targeting `arm64-v8a` with R8 code & resource shrinking enabled:

```bash
# Copy signing template (optional for local unsigned release verification)
cp keystore.properties.example keystore.properties

# Build GitHub / Obtainium FOSS Release APK (full Root & OTG Rescue workbench enabled)
./gradlew assembleFossRelease

# Build Google Play Release App Bundle (root partition flashing & external donation links disabled)
./gradlew bundlePlayRelease

# Run unit tests
./gradlew testFossDebugUnitTest
```

Starter `.amtprofile` presets are available in [`/profiles`](profiles/):
- [`profiles/pixel-debloat-safe.amtprofile`](profiles/pixel-debloat-safe.amtprofile)
- [`profiles/snappy-stock-075x.amtprofile`](profiles/snappy-stock-075x.amtprofile)
- [`profiles/privacy-dns-hardening.amtprofile`](profiles/privacy-dns-hardening.amtprofile)

---

## License, Support & Attribution

- **License:** Distributed under the **GNU General Public License v3.0 (GPLv3)**. See [`LICENSE`](LICENSE) for the full text.
- **Bug Reports & Diagnostics:** Open a GitHub Issue or email `supportdroidjunkie@gmail.com` directly from ColdShell's built-in Flight Recorder.
- **Support Development (FOSS):** If ColdShell saves you time, you can support ongoing open-source work at [buymeacoffee.com/droidjunkie](https://buymeacoffee.com/droidjunkie).
