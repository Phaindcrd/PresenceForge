<div align="center">
  <img src="docs/assets/presenceforge-banner.svg" alt="PresenceForge — Discord Rich Presence Studio for Android" width="100%" />

  <br />
  <br />

  <p>
    <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="PresenceForge app icon" width="44" height="44" />
  </p>

  <h1>PresenceForge</h1>

  <p>
    <strong>Native Android Studio for configuring, previewing, and automating Discord Rich Presence.</strong>
  </p>

  <p>
    Built with Kotlin, Jetpack Compose, Room, DataStore, and a C++17 JNI bridge to the official Discord Social SDK <code>1.11.24259</code>.
  </p>

  <p>
    <a href="https://github.com/Phaindcrd/PresenceForge/actions/workflows/build-apk.yml">
      <img src="https://github.com/Phaindcrd/PresenceForge/actions/workflows/build-apk.yml/badge.svg" alt="PresenceForge CI" />
    </a>
    <a href="LICENSE">
      <img src="https://img.shields.io/badge/License-MIT-5865F2.svg?style=flat" alt="MIT License" />
    </a>
    <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024--35)-3DDC84.svg?style=flat" alt="Android 7.0+ (API 24-35)" />
    <img src="https://img.shields.io/badge/Kotlin-2.1%20%C2%B7%20Compose-7F52FF.svg?style=flat" alt="Kotlin 2.1 and Jetpack Compose" />
  </p>

  <p>
    <a href="#features">Features</a> ·
    <a href="#build-from-source">Build from Source</a> ·
    <a href="#initial-setup">Initial Setup</a> ·
    <a href="#privacy--security">Privacy &amp; Security</a> ·
    <a href="#architecture">Architecture</a> ·
    <a href="#known-limitations">Limitations</a> ·
    <a href="CONTRIBUTING.md">Contributing</a> ·
    <a href="https://github.com/Phaindcrd/PresenceForge/issues">Issues</a>
  </p>
</div>

---

## Overview

**PresenceForge** (`phaindcrd.presenceforge`) is an open-source Android application for creating, testing, and managing Discord Rich Presence activities directly on-device via the Discord Social SDK's local RPC bridge to the signed-in Discord Android app.

> **Release status:** PresenceForge is currently in pre-release stabilization toward `v1.0`. No official production-signed GitHub Release APK has been published yet. The CI workflow builds a **debug APK** and runs release-mode unit tests, lint, license checks, and R8 minification verification (`assembleRelease` using the debug signing key).

---

## Features

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>Studio &amp; Live Preview</h3>
      Configure activity type, name, details, state, clickable URLs, large/small/invite-cover artwork, party size &amp; privacy, timestamps (count-up, countdown, start/end, looping), and up to 2 buttons. Live Preview reflects your edits in real time without touching Discord until you tap <strong>Apply</strong>.
    </td>
    <td width="50%" valign="top">
      <h3>Preset Manager &amp; Artwork Library</h3>
      Create, edit, rename, duplicate, favorite, search, filter by folder, and delete presets with confirmation dialogs—kept isolated from your active Studio draft. Includes 46 built-in templates, Style Helper text presets, JSON/QR sharing, an HTTPS image validator, and a 1:1 1024&times;1024 PNG cropper.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Auto Presence Rules &amp; Now Playing</h3>
      Deterministic rule engine with priority + stable lower-ID tie-breaking, manual override pause/resume, and configurable fallback policies (<code>Keep Current</code>, <code>Apply Default Preset</code>, <code>Clear Presence</code>). Supports charging, external audio output, time schedule, optional Foreground App (Usage Access), optional Media/Now Playing (Notification Listener), and preset rotation.
    </td>
    <td width="50%" valign="top">
      <h3>Diagnostics &amp; SAF Backup / Restore</h3>
      On-demand Diagnostics Dashboard showing verifiable status badges (<code>OK</code> / <code>Warning</code> / <code>Error</code> / <code>Unknown</code>) for Discord app presence, SDK binding, permissions, Room config integrity, artwork checks, and a bounded in-memory log (200 entries with token/secret redaction). Schema v2 JSON export/import via Android Storage Access Framework with <code>MERGE</code> / <code>REPLACE</code> conflict strategies and transactional ID remapping.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Quick Access &amp; Offline Quest Companion</h3>
      Foreground Service keepalive with notification controls, Quick Settings tile, Jetpack Glance home-screen widget, optional boot-restore toggle, and a manual offline Quest session timer, Orbs ledger, and wishlist tracker.
    </td>
    <td width="50%" valign="top">
      <h3>Theming, Refresh Rate &amp; 13 Locales</h3>
      Light, Dark, and System theme modes with 10 curated palettes (including AMOLED Black and Midnight Graphite), custom typography, UI scale &amp; corner radius controls, reduced-motion support, selectable display refresh-rate targets, and full localization across 13 locales (<code>en</code>, <code>vi</code>, <code>es</code>, <code>fr</code>, <code>hi</code>, <code>it</code>, <code>ja</code>, <code>km</code>, <code>ko</code>, <code>lo</code>, <code>pt</code>, <code>ru</code>, <code>zh-rCN</code>).
    </td>
  </tr>
</table>

---

## Screenshots

Real-device screenshots of the redesigned UI have not been captured and committed yet. The graphic in the header above is a conceptual SVG banner—not a screenshot of a released build.

Planned captures before tagging `v1.0`:
- **Studio & Live Preview** (AMOLED Black + Light mode)
- **Preset Manager & Built-in Templates**
- **Auto Presence Rules & Manual Override**
- **Diagnostics Dashboard, SAF Backup Preview & About**

---

## Requirements & Compatibility

| Component | Version / Requirement |
| --- | --- |
| **Android OS** | Android 7.0 – Android 15 (`minSdk 24`, `targetSdk 35`, `compileSdk 35`) |
| **Supported ABIs** | `arm64-v8a`, `armeabi-v7a`, `x86_64` |
| **Discord Client** | Official Discord Android app (`com.discord`) installed and signed in |
| **Discord Social SDK** | `DiscordSocialSdk-1.11.24259` (`discord_partner_sdk.aar`, proprietary — not committed to Git) |
| **Build Toolchain** | JDK 17 · Gradle `8.10.2` · AGP `8.7.3` · Kotlin `2.1.0` · Android NDK `27.0.12077973` · CMake `3.22.1` |

---

## Build from Source

> **Important prerequisite:** The proprietary Discord Social SDK AAR (`discord_partner_sdk.aar`) is intentionally excluded from this public repository per Discord's SDK terms. Contributors cannot compile the native `:engine` SDK bridge until they place an authorized copy of the AAR locally.

### 1. Obtain the Discord Social SDK AAR
1. Open the [Discord Developer Portal](https://discord.com/developers/applications) with an authorized Team-owned application.
2. Navigate to **Discord Social SDK &rarr; Downloads** and download `DiscordSocialSdk-1.11.24259.zip`.
3. Extract `lib/release/discord_partner_sdk.aar` and copy it to:
   ```text
   engine/libs/discord_partner_sdk.aar
   ```
   *(This path is gitignored and guarded by CI so proprietary binaries are never committed.)*

### 2. Install Android Build Tools
Install **JDK 17**, **Android SDK Platform 35**, **Build Tools 35.0.0**, **NDK 27.0.12077973**, and **CMake 3.22.1** via Android Studio SDK Manager or `sdkmanager`.

### 3. Run Tests, Lint & Build Debug APK
```bash
# Unit tests, Android Lint, and Debug APK
gradle testDebugUnitTest lintDebug assembleDebug --no-daemon

# Release unit tests, Release Lint, Licensee audit, and R8 release assembly check
gradle testReleaseUnitTest lintRelease licenseeAndroidRelease assembleRelease --no-daemon
```

Debug APK output:
```text
app/build/outputs/apk/debug/app-debug.apk
```

---

## Initial Setup

1. Install the built APK on an Android device where the official **Discord** app (`com.discord`) is installed and signed in.
2. Open **Settings &rarr; Discord Application ID** in PresenceForge and enter the numeric Application ID from your [Discord Developer Portal](https://discord.com/developers/applications) application.
3. Return to **Studio**, configure your Rich Presence fields (or pick a template from **Library**), inspect the **Live Preview**, and toggle **Show Rich Presence** on.
4. *(Optional)* Grant **Notification Access** only if you want Media / Now Playing detection, and **Usage Access** only if you use Foreground App automation rules.

For troubleshooting visibility issues (Activity Privacy, Invisible status, permissions), see [SUPPORT.md](SUPPORT.md).

---

## Privacy & Security

- **Local-first storage:** Presets, rules, quests, and preferences are stored locally in Room (`presenceforge.db`) and DataStore (`presenceforge_prefs`) with `android:allowBackup="false"`.
- **Network hardening:** `usesCleartextTraffic="false"` and `network_security_config.xml` restrict traffic to HTTPS using system trust anchors. Both `ImageUrlValidator` (HTTPS `HEAD` validation with redirects disabled) and Coil's `SafeImageHttpClient` (used by `ManagedAsyncImage` for in-app previews, with HTTPS-to-HTTP downgrades blocked and per-hop HTTPS redirect validation) enforce HTTPS port 443 without URL credentials, `Proxy.NO_PROXY`, IANA IPv4/IPv6 special-purpose non-global address filtering (RFC 6890 / RFC 8190 / RFC 9602 / RFC 9637 / RFC 9780), and connected peer-IP checks prior to TCP/TLS (`PublicAddressValidatingDns`, `PublicAddressEnforcingSocketFactory`, and `PublicAddressEnforcingSslSocketFactory`). Local image rendering in `ManagedAsyncImage` is restricted to app-owned `library_images` and `local_covers` files.
- **No user password or user token prompt:** The documented workflow publishes via your Discord Application ID through the local Discord Social SDK bridge. Backups and single-preset exports exclude Application IDs, tokens, diagnostic logs, and local device file paths; diagnostic logs redact tokens, secrets, URL credentials, and private Android data paths.
- **Honest scope:** PresenceForge does not include an app-owned backend or custom analytics SDK, but external services you interact with (Discord, GitHub Releases API, Discord Portal Assets API/CDN, GitHub Pages built-in template artwork at `phaindcrd.github.io/PresenceForge-assets/assets/`, user-supplied HTTPS image hosts, or third-party browser links) and the proprietary Discord Social SDK AAR operate under their own privacy practices.

Read the full [Privacy Notice](PRIVACY.md) and [Security Policy](SECURITY.md) for details.

---

## Architecture

```text
PresenceForge/
├── app/            # Jetpack Compose UI, Hilt DI, Room DB (v4), DataStore, Services, Glance Widget, WorkManager
├── engine/         # PresenceEngine contract, ActivityModel, Artwork URL resolver, C++17 JNI bridge (discord_jni.cpp)
├── discord_sdk/    # Conditional Gradle wrapper module included only when engine/libs/discord_partner_sdk.aar exists
└── .github/        # PresenceForge CI workflow (PR + main + workflow_dispatch with private SDK checksum verification)
```

---

## Known Limitations

- **Discord SDK activity types:** `Streaming` (no top-level `stream_url` in `discordpp::Activity`), `CustomStatus`, and `HangStatus` have Discord Social SDK / client limitations and may be coerced or ignored by Discord.
- **Background & OEM restrictions:** Long-running foreground services (`specialUse`) and boot-time auto-restore (`RECEIVE_BOOT_COMPLETED`) are subject to Android 14–15 restrictions and manufacturer-specific battery policies.
- **Release signing & hardware QA:** `app/build.gradle.kts` currently points `buildTypes.release` at the debug signing config while production signing credentials are kept out of the repository; CI verifies R8 minification (`assembleRelease`) and unit/lint checks, but physical-device smoke tests and signed release installs must be performed separately before tagging `v1.0`.
- **Third-party SDK manifest components:** `discord_partner_sdk.aar` merges additional SDK components/permissions into the final manifest; voice/Bluetooth permissions are stripped in `AndroidManifest.xml`, while remaining SDK declarations are tracked for pre-release review.

---

## Documentation

| Document | Purpose |
| --- | --- |
| [PRIVACY.md](PRIVACY.md) | Data flows, local storage, network requests, and optional Android permissions |
| [SECURITY.md](SECURITY.md) | Vulnerability reporting and secret/SDK handling policy |
| [SUPPORT.md](SUPPORT.md) | Rich Presence troubleshooting and bug-report guidance |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Toolchain versions, build commands, and pull-request checklist |
| [CHANGELOG.md](CHANGELOG.md) | Release history and unreleased status |
| [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) | Licensee dependency inventory and Discord Social SDK notice |
| [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) | Community participation guidelines |

---

## Contributing

Contributions, bug reports, accessibility improvements, and well-tested fixes are welcome. Please read [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) before opening a pull request.

---

## License & Acknowledgements

- PresenceForge project-owned source code is licensed under the [MIT License](LICENSE).
- The **Discord Social SDK** is a separately governed proprietary component subject to the [Discord Social SDK Terms](https://support-dev.discord.com/hc/en-us/articles/30225844245271-Discord-Social-SDK-Terms) and is not covered by the MIT License.
- Open-source library licenses are inventoried in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) and validated in CI via Cash App Licensee.

*PresenceForge is an independent community project and is not endorsed by or affiliated with Discord.*
