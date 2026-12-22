<div align="center">
  <img src="docs/assets/presenceforge-banner.svg" alt="PresenceForge — Discord Rich Presence Studio for Android (conceptual banner)" width="100%" />

  <br />
  <br />

  <p>
    <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="PresenceForge app icon" width="48" height="48" />
  </p>

  <h1>PresenceForge</h1>

  <p>
    <strong>Native Android studio for crafting, previewing, and automating Discord Rich Presence.</strong>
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
    <img src="https://img.shields.io/badge/Android-7.0%E2%80%9315%20(API%2024%E2%80%9335)-3DDC84.svg?style=flat" alt="Android 7.0 to 15 (API 24-35)" />
    <img src="https://img.shields.io/badge/Kotlin-2.1%20%C2%B7%20Compose-7F52FF.svg?style=flat" alt="Kotlin 2.1 and Jetpack Compose" />
  </p>

  <p>
    <a href="#features">Features</a> ·
    <a href="#installation">Installation</a> ·
    <a href="#quick-start">Quick Start</a> ·
    <a href="#permissions--integrations">Permissions</a> ·
    <a href="#privacy--security">Privacy &amp; Security</a> ·
    <a href="#build-from-source">Build from Source</a> ·
    <a href="#faq--troubleshooting">FAQ</a> ·
    <a href="CONTRIBUTING.md">Contributing</a>
  </p>
</div>

---

## Overview

**PresenceForge** (`phaindcrd.presenceforge`, target `v1.0` / `versionCode 1`) is an open-source Android application for designing, previewing, and publishing custom Discord Rich Presence activities directly on-device. Instead of requiring a desktop client or asking for your Discord password or user token, PresenceForge communicates with the official signed-in Discord Android app (`com.discord`) through the Discord Social SDK's local RPC bridge.

> [!NOTE]
> **Pre-release status:** No official production-signed GitHub Release APK or Google Play listing has been published yet. The [PresenceForge CI workflow](https://github.com/Phaindcrd/PresenceForge/actions/workflows/build-apk.yml) validates debug and release unit tests, Android Lint, Cash App Licensee, `assembleDebug`, and R8 `assembleRelease` (currently signed with the debug keystore until production signing is configured).

---

## Features

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>Studio, Live Preview &amp; Active RP Status</h3>
      Configure activity type, name, details, state, clickable URLs, large/small/invite-cover artwork, party size &amp; privacy, timestamps (count-up, countdown, start/end, looping), and up to 2 buttons. Live Preview updates locally as you edit without touching Discord until you apply, while status indicators clearly distinguish <strong>Selected</strong>, <strong>Published</strong>, and <strong>Automation Rule</strong> states alongside the SDK-verified Discord handle when exposed by the client.
    </td>
    <td width="50%" valign="top">
      <h3>Preset Manager &amp; Aesthetic Preset Library</h3>
      Create, edit, rename, duplicate, favorite, search, filter by folder, and delete presets with confirmation dialogs—isolated from your active Studio draft. Includes <strong>89 curated aesthetic presets across 12 categories</strong> (Y2K, Emo/Dark Academia, Cybercore, Anime/Manga, Dark Fantasy, Gaming/Esports, Rhythm/Indie, Lo-Fi, Dreamcore, Minimalist, Meme, Seasonal) with Clean/Medium/Expressive Unicode decoration, animated GIF in-app previews, Style Helper, JSON/QR sharing, HTTPS image validation, and a 1:1 1024&times;1024 PNG cropper.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Auto Presence Rules &amp; Now Playing</h3>
      Deterministic rule engine with priority + stable lower-ID tie-breaking, manual override pause/resume, and configurable fallback policies (<code>Keep Current</code>, <code>Apply Default Preset</code>, <code>Clear Presence</code>). Supports charging, external audio output, time schedules, optional Foreground App detection (Usage Access), optional Media / Now Playing (Notification Access), and preset rotation.
    </td>
    <td width="50%" valign="top">
      <h3>Diagnostics &amp; SAF Backup / Restore v2</h3>
      On-demand Diagnostics Dashboard showing verifiable status badges (<code>OK</code> / <code>Warning</code> / <code>Error</code> / <code>Unknown</code>) for Discord app presence, SDK binding, permissions, Room config integrity, artwork checks, and a bounded 200-entry redacted log. Schema v2 JSON backup/restore via Android Storage Access Framework with transactional <code>MERGE</code> / <code>REPLACE</code> conflict strategies and strict ID remapping.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>Quick Access &amp; Offline Quest Companion</h3>
      Foreground Service keepalive with notification controls, Quick Settings tile, Jetpack Glance home-screen widget, optional boot-restore toggle, and an offline manual Quest session timer, Orbs ledger, and wishlist tracker.
    </td>
    <td width="50%" valign="top">
      <h3>Theming, Motion &amp; 13 Locales</h3>
      Light, Dark, and System theme modes with <strong>20 curated palettes</strong> (including AMOLED Black, Midnight Graphite, Discord Blurple, Cyberpunk Neon, Sage Mint, and Rose Quartz), custom typography, UI scale &amp; corner radius controls, reduced-motion compliance, display refresh-rate targets, and full localization across 13 locales (<code>en</code>, <code>vi</code>, <code>es</code>, <code>fr</code>, <code>hi</code>, <code>it</code>, <code>ja</code>, <code>km</code>, <code>ko</code>, <code>lo</code>, <code>pt</code>, <code>ru</code>, <code>zh-rCN</code>).
    </td>
  </tr>
</table>

---

## Screenshots & Preview

Real-device screenshots of the redesigned Material 3 interface have not yet been captured and committed to the repository. The header graphic above is a **conceptual SVG banner**—not a screenshot of a released build.

Planned real-device captures prior to tagging `v1.0`:

- **Studio, Live Preview & Active RP Status** (AMOLED Black + Light mode)
- **Preset Manager & Built-in Templates**
- **Auto Presence Rules & Manual Override**
- **Diagnostics Dashboard, SAF Backup Preview & About**

---

## Installation

Because PresenceForge has not published a signed GitHub Release yet, the only supported installation path today is building a debug APK from source using an authorized copy of the Discord Social SDK AAR (see [Build from Source](#build-from-source)).

- **Minimum Android version:** Android 7.0 (API 24)
- **Target Android version:** Android 15 (API 35)
- **Supported ABIs:** `arm64-v8a`, `armeabi-v7a`, `x86_64`

---

## Quick Start

1. **Install & sign in to Discord:** Ensure the official **Discord** Android app (`com.discord`) is installed and signed in on your device.
2. **Configure your Application ID:** Open **Settings &rarr; Discord Application ID** in PresenceForge and enter the numeric Application ID from your [Discord Developer Portal](https://discord.com/developers/applications) application.
3. **Design & publish:** Open **Studio**, customize your Rich Presence fields (or pick a built-in template from **Library**), check **Live Preview**, and enable **Show Rich Presence**.
4. **Enable optional automation *(if needed)*:** Grant **Notification Access** only for Media / Now Playing rules, and **Usage Access** only for Foreground App automation rules.

---

## Permissions & Integrations

PresenceForge requests only permissions tied to implemented features and explicitly strips unused audio/Bluetooth permissions inherited from the native SDK (`RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `BLUETOOTH`, `BLUETOOTH_CONNECT` via `tools:node="remove"` in `AndroidManifest.xml`).

| Permission / Access | Scope | Purpose |
| --- | --- | --- |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Required | HTTPS image validation/previews, Discord Portal asset metadata, GitHub Releases update checks |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Required for keepalive | Maintains active Rich Presence session and Quest timer while backgrounded |
| `POST_NOTIFICATIONS` | Optional (Android 13+) | Displays foreground service keepalive status and quick actions |
| `RECEIVE_BOOT_COMPLETED` | Optional (user toggle) | Restores Rich Presence after device restart when boot-restore is enabled |
| **Notification Listener** | Optional (Android Settings) | Reads active media metadata (`{track}`, `{artist}`) for Now Playing & automation rules |
| `PACKAGE_USAGE_STATS` (**Usage Access**) | Optional (Android Settings) | Detects foreground app (`{app}`) for app-triggered automation rules |

### Discord Integration & Limits

- PresenceForge connects to `com.discord` through the official **Discord Social SDK** (`1.11.24259`) via a C++17 JNI layer (`:engine`).
- **Activity type constraints:** `Streaming` (no top-level `stream_url` in `discordpp::Activity`), `CustomStatus`, and `HangStatus` have Discord SDK/client limitations and may be coerced or ignored by Discord.
- **Account identity:** The verified Discord handle is displayed only when the SDK's `GetDiscordClientConnectedUser` returns an authenticated user; otherwise PresenceForge displays an honest unavailable state rather than guessing.

---

## Privacy & Security

- **Local-first storage:** Presets, rules, quests, and preferences are stored locally in Room (`presenceforge.db`) and DataStore (`presenceforge_prefs`) with `android:allowBackup="false"`.
- **Network hardening:** `usesCleartextTraffic="false"` and `network_security_config.xml` restrict traffic to HTTPS using system trust anchors. Both `ImageUrlValidator` (HTTPS `HEAD` validation with redirects disabled) and Coil's `SafeImageHttpClient` (used by `ManagedAsyncImage` for in-app previews, blocking HTTPS-to-HTTP downgrades and re-validating every HTTPS redirect hop with a 10 MB streaming cap) enforce HTTPS port 443 without URL credentials, `Proxy.NO_PROXY`, IANA IPv4/IPv6 special-purpose non-global address filtering (RFC 6890 / RFC 8190 / RFC 9602 / RFC 9637 / RFC 9780), and connected peer-IP checks prior to TCP/TLS (`PublicAddressValidatingDns`, `PublicAddressEnforcingSocketFactory`, and `PublicAddressEnforcingSslSocketFactory`). Local `file://` rendering in `ManagedAsyncImage` is isolated to app-private `library_images` and `local_covers` directories.
- **No password or user-token prompt:** The documented workflow uses your numeric Discord Application ID over the local Discord Social SDK bridge. Backups and single-preset exports omit Application IDs, tokens, diagnostic logs, and private file paths; diagnostic logs redact tokens, secrets, URL credentials, and Android data paths.
- **External service disclosure:** PresenceForge includes no app-owned backend or custom analytics SDK, but external services you trigger (Discord, GitHub Releases API, Discord Portal Assets API/CDN, GitHub Pages built-in template artwork at `phaindcrd.github.io/PresenceForge-assets/assets/`, user-supplied HTTPS image hosts, or external browser links) and the proprietary Discord Social SDK AAR operate under their own privacy policies.

See [PRIVACY.md](PRIVACY.md) for full data-flow disclosures and [SECURITY.md](SECURITY.md) for vulnerability reporting.

---

## Build from Source

> [!IMPORTANT]
> **Proprietary SDK prerequisite:** The Discord Social SDK AAR (`discord_partner_sdk.aar`) is excluded from this public repository to respect Discord's SDK distribution terms. You must place an authorized copy locally before compiling the native `:engine` bridge.

### Toolchain Requirements

| Component | Version |
| --- | --- |
| **JDK** | 17 |
| **Gradle / AGP** | Gradle `8.10.2` · Android Gradle Plugin `8.7.3` |
| **Kotlin** | `2.1.0` |
| **Android SDK** | Platform `35` · Build Tools `35.0.0` |
| **Android NDK / CMake** | NDK `27.0.12077973` · CMake `3.22.1` |
| **Discord Social SDK** | `DiscordSocialSdk-1.11.24259` (`discord_partner_sdk.aar`) |

### Build Steps

1. **Obtain `discord_partner_sdk.aar`:** Download `DiscordSocialSdk-1.11.24259.zip` from the [Discord Developer Portal](https://discord.com/developers/applications) (**Discord Social SDK &rarr; Downloads**), extract `lib/release/discord_partner_sdk.aar`, and place it at:
   ```text
   engine/libs/discord_partner_sdk.aar
   ```
   *(Gitignored and verified by CI so proprietary binaries are never committed.)*
2. **Install SDK components:** Ensure JDK 17, Android Platform 35, Build Tools 35.0.0, NDK `27.0.12077973`, and CMake `3.22.1` are installed.
3. **Run verification & build:**
   ```bash
   # Debug unit tests, Android Lint, and Debug APK
   gradle testDebugUnitTest lintDebug assembleDebug --no-daemon

   # Release unit tests, Release Lint, Licensee audit, and R8 release assembly check
   gradle testReleaseUnitTest lintRelease licenseeAndroidRelease assembleRelease --no-daemon
   ```
   Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`

---

## Architecture

```text
PresenceForge/
├── app/            # Jetpack Compose UI, Hilt DI, Room DB (v4), DataStore, Services, Glance Widget, WorkManager
├── engine/         # PresenceEngine contract, ActivityModel, Artwork URL resolver, C++17 JNI bridge (discord_jni.cpp)
├── discord_sdk/    # Conditional Gradle wrapper module included only when engine/libs/discord_partner_sdk.aar exists
└── .github/        # CI workflow (PR + main + workflow_dispatch with private SDK checksum verification)
```

---

## FAQ & Troubleshooting

<details>
<summary><strong>Why isn't my Rich Presence showing up on Discord?</strong></summary>

1. Confirm the official **Discord** Android app (`com.discord`) is installed and signed in.
2. Check **Discord Settings &rarr; Activity Privacy** and make sure your Discord status is not set to **Invisible**.
3. Verify your numeric **Discord Application ID** in PresenceForge **Settings**.
4. Run **Settings &rarr; Diagnostics** to inspect SDK binding, permission status, and recent redacted logs. See [SUPPORT.md](SUPPORT.md) for details.

</details>

<details>
<summary><strong>Why do locally cropped images preview in PresenceForge but not show to other Discord users?</strong></summary>

Cropped images saved in app-private storage (`local_covers` / `library_images`) can be previewed locally, but Discord's clients cannot fetch private files from your phone. To display custom artwork to other users on Discord, use a public HTTPS image URL or an asset key uploaded to your Discord Developer Portal application.

</details>

<details>
<summary><strong>Why do background keepalive or boot-restore stop on some devices?</strong></summary>

Android 14–15 `specialUse` foreground-service rules and manufacturer-specific battery optimizers can restrict background restarts or long-running services. Physical-device behavior varies by OEM; review battery optimization settings for PresenceForge if keepalive is interrupted.

</details>

<details>
<summary><strong>Why does a fresh clone fail to compile the native SDK bridge?</strong></summary>

`engine/libs/discord_partner_sdk.aar` is proprietary and intentionally excluded from Git. Follow [Build from Source](#build-from-source) to place your authorized SDK AAR locally.

</details>

---

## Roadmap (`v1.0` Readiness)

PresenceForge's core Android architecture, Studio, Preset Manager, Auto Presence Rules, Diagnostics, SAF Backup v2, network hardening, Material 3 polish, and 13-locale localization are implemented and verified in CI. Remaining items before tagging the first official `v1.0.0` release:

- [ ] Physical-device & OEM smoke testing across Android 7.0 – 15 (foreground-service keepalive, boot restore, Discord local RPC round-trip).
- [ ] Capture and commit real-device screenshots for the README gallery.
- [ ] Configure production release signing outside the public repository.
- [ ] Publish the first signed `v1.0.0` APK on GitHub Releases.

---

## Documentation & Contributing

| Document | Purpose |
| --- | --- |
| [PRIVACY.md](PRIVACY.md) | Data flows, local storage, network requests, and optional permissions |
| [SECURITY.md](SECURITY.md) | Vulnerability reporting and secret/SDK handling policy |
| [SUPPORT.md](SUPPORT.md) | Rich Presence troubleshooting and bug-report checklist |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Toolchain versions, build commands, and pull-request checklist |
| [CHANGELOG.md](CHANGELOG.md) | Release history and unreleased status |
| [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) | Licensee dependency inventory and Discord Social SDK notice |
| [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) | Community participation guidelines |

Contributions, bug reports, accessibility fixes, and localized copy improvements are welcome. Review [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md), or open an issue on the [GitHub Issue Tracker](https://github.com/Phaindcrd/PresenceForge/issues).

---

## License & Acknowledgements

- PresenceForge project-owned source code is licensed under the [MIT License](LICENSE).
- The **Discord Social SDK** is a separately governed proprietary component subject to the [Discord Social SDK Terms](https://support-dev.discord.com/hc/en-us/articles/30225844245271-Discord-Social-SDK-Terms) and is not covered by the MIT License.
- Open-source dependencies are tracked in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) and audited in CI via Cash App Licensee.

*Maintained by [Phaindcrd](https://github.com/Phaindcrd). PresenceForge is an independent open-source project and is not affiliated with or endorsed by Discord Inc.*
