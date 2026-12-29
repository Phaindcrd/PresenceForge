<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/presenceforge-banner-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/assets/presenceforge-banner-light.svg">
  <img alt="PresenceForge - Custom Discord Rich Presence Studio for Android" src="docs/assets/presenceforge-banner-dark.svg" width="100%">
</picture>

<br/><br/>

[![Android CI](https://github.com/Phaindcrd/PresenceForge/actions/workflows/build-apk.yml/badge.svg?branch=main)](https://github.com/Phaindcrd/PresenceForge/actions/workflows/build-apk.yml)
[![Release v1.0](https://img.shields.io/badge/release-v1.0-16A34A?style=flat-square&labelColor=27272A)](https://github.com/Phaindcrd/PresenceForge/releases/tag/v1.0)
![Android](https://img.shields.io/badge/Android-7.0%2B%20(API%2024--35)-111111?style=flat-square&labelColor=27272A)
![Kotlin](https://img.shields.io/badge/Kotlin-2.1.0-111111?style=flat-square&labelColor=27272A)
[![License: MIT](https://img.shields.io/badge/License-MIT-111111?style=flat-square&labelColor=27272A)](LICENSE)

<p>
  <a href="#overview">Overview</a> &nbsp;&middot;&nbsp;
  <a href="#download">Download</a> &nbsp;&middot;&nbsp;
  <a href="#capabilities">Capabilities</a> &nbsp;&middot;&nbsp;
  <a href="#architecture">Architecture</a> &nbsp;&middot;&nbsp;
  <a href="#build-from-source">Build</a> &nbsp;&middot;&nbsp;
  <a href="#privacy--security">Privacy &amp; Security</a> &nbsp;&middot;&nbsp;
  <a href="#documentation">Docs</a>
</p>

</div>

---

## Overview

**PresenceForge** (`phaindcrd.presenceforge`, **`v1.0`**) is an open-source Android application for designing, previewing, and publishing custom **Discord Rich Presence** directly from an Android device.

Built on the official **Discord Social SDK** (`1.11.24259`) via native JNI (`:engine`), PresenceForge authenticates through official **Discord OAuth2 PKCE (`S256`)** or local Discord IPC - without ever asking for your Discord password, session cookies, or user token.

## Download

- **Latest Stable Release:** [**PresenceForge `v1.0`**](https://github.com/Phaindcrd/PresenceForge/releases/tag/v1.0) (`PresenceForge-v1.0-universal.apk` + `SHA256SUMS.txt`, RSA-4096 signed and `apksigner`-verified via [Release PresenceForge](.github/workflows/release.yml)).
- **Verify integrity before installing:**
  ```bash
  sha256sum -c SHA256SUMS.txt
  ```

---

## Capabilities

| Area | Implemented Behavior |
| :--- | :--- |
| **Rich Presence Studio** | 4-card collapsible editor covering Activity Type (`Playing`, `Listening`, `Watching`, `Competing`, plus optional experimental modes), GIF & Static Artwork / Small Picture pickers, Text Styling, Timers (`Elapsed`, `Countdown`, `Looping`, `Exact Start/End`), Buttons, Party slots, Platform mask, interactive 3-step OAuth2 Connect Discord guide, and live payload inspector. |
| **Live Discord Preview** | Real-time Discord profile popout, member list, and DM previews with pixel-aligned large/small artwork compositing, verified account badge (`DisplayName`, `@username`, avatar), live elapsed/remaining timer, stable semantic status badges (`LIVE`, `EDITED`, `SYNCING`, `PAUSED`, `ERROR`, `PREVIEW`), and 1:1 parity with Discord Media Proxy URLs. |
| **Text Style & Symbols** | **30** Unicode text styles (`Bold`, `Italic`, `Serif`, `Script`, `Fraktur`, `Double-Struck`, `Mono`, `Small Caps`, `Fullwidth`, `Circled`, `Squared`, `Parenthesized`, and more), quick case/spacing transforms (`UPPER`, `lower`, `Title`, `S p a c e d`), lossless plain-text reset, **20** aesthetic frames, **14** dividers, and **115+** categorized symbols & kaomoji. |
| **Templates & Preset Library** | **150** curated templates across **12** aesthetic categories backed by **207 validated public assets** (122 static PNGs + 85 animated GIFs) on [`Phaindcrd/PresenceForge-assets`](https://github.com/Phaindcrd/PresenceForge-assets), 3-tier Unicode Decoration Styles (`Clean`, `Styled`, `Maximalist`) with live in-preview style overrides, plus saved presets, folders, favorites, search, and JSON/QR sharing. |
| **Performance & Low-Latency Sync** | 96 MB Coil GIF disk cache, validated public DNS caching, HTTP/2 connection pooling, and scroll-ahead GIF prefetching in Templates; adaptive JNI callback pump (`0ms` wake-up, `6ms` active / `32ms` idle) and active gateway session reuse for fast Rich Presence updates on Discord. |
| **Automation, Keeper & Updates** | Foreground Keeper service (`specialUse`), deterministic priority-based Auto Presence rules (foreground app, media/Now Playing, battery, audio output, schedules), Quick Settings tile, Glance home widget, optional boot restoration, and live GitHub Releases update indicator (green `v1.0` when up to date, amber `v1.0` + amber Settings navigation dot when a newer release is available). |
| **Backup & Diagnostics** | Transactional Storage Access Framework (SAF) v2 JSON backup/restore (`MERGE` and `REPLACE` with strict ID remapping), streamlined Diagnostics health checks, and 200-entry redacted log export. |
| **Customization & Locales** | **20** dark/light/AMOLED color themes, **10** built-in font families with **Nunito** as the default font, smooth precision sliders for Global UI Scale (`0-200%`) and Corner Radius (`0-28dp`), reduced-motion compliance, and full localization across **13 languages**. |

---

## Quick Start

1. **Create a Discord Application** in the [Discord Developer Portal](https://discord.com/developers/applications) and copy its numeric **Application ID**.
2. **Configure PresenceForge**: open **Settings &rarr; Discord Application** and paste your Application ID (tap the collapsible guide inside Settings if you need a walkthrough).
3. **Connect Discord Account** (recommended for reliable Android publishing & account tracking): tap **Connect Discord** in **Studio** and follow the built-in 3-step guide to copy `presenceforge://oauth/callback`, enable **Public Client** under **OAuth2 &rarr; Redirects**, and authorize with OAuth2 PKCE (`S256`). Local Discord IPC also works when Discord for Android is running.
4. **Customize & Publish**: pick a template from **Library** (preview and tune its Decoration Style directly before applying) or craft your own in **Studio**, then tap **Publish**.

> [!IMPORTANT]
> **Visibility requirement:** Discord displays Rich Presence only when your Discord account status is not set to **Invisible** and **Activity Privacy** is enabled in Discord Settings.

---

## Architecture

```text
PresenceForge
├── app/                     # Jetpack Compose UI, Hilt DI, Room DB, DataStore, Services
│   ├── data/                # Room entities/DAOs (presets, rules, images, quests), DataStore prefs
│   ├── domain/              # Template catalog, Unicode/Style engine, URL validator, OAuth2 PKCE, Update monitor, Backup v2
│   ├── service/             # PresenceKeeperService, PresenceSessionController, AutomationCoordinator, MediaMonitor, Quick Tile
│   └── ui/                  # Studio, Library, Settings, LivePreview, StartingScreen, SmoothComponents
├── engine/                  # Native JNI wrapper & Discord Social SDK bridge
│   ├── src/main/cpp/        # CMake + discord_jni.cpp (adaptive callback pump & Rich Presence marshalling)
│   └── src/main/java/       # BuiltInArtworkUrlResolver, DiscordAssetSanitizer, DiscordSdkAndroidBridge
└── tools/assets-pipeline/   # Manifest validator & baseline manifest for PresenceForge-assets
```

### Artwork Delivery Pipeline

- **In-App Preview & Discord Parity:** Curated GIF (`gif_*`), anime scene (`anime_*`), and portrait avatar (`avatar_*`) keys resolve through `BuiltInArtworkUrlResolver` to public HTTPS URLs on `https://phaindcrd.github.io/PresenceForge-assets/assets/`. Both Coil (`ManagedAsyncImage`, backed by a 96 MB disk cache + scroll-ahead prefetching) and the Discord Social SDK payload (`DiscordAssetSanitizer`) consume the exact same resolved URLs.
- **Local Image Isolation:** User-cropped local images are stored privately inside app storage (`library_images`, `local_covers`), previewed locally only, and strictly stripped by `DiscordAssetSanitizer` before native SDK calls - never exposing device file paths to Discord.

---

## Build from Source

### Toolchain Requirements

| Component | Version |
| :--- | :--- |
| **JDK** | 17 |
| **Gradle / AGP / Kotlin** | `8.10.2` / `8.7.3` / `2.1.0` |
| **Android SDK** | Platform `35` · Build Tools `35.0.0` (`minSdk 24`, `targetSdk 35`) |
| **Android NDK / CMake** | `27.0.12077973` / `3.22.1` |
| **Discord Social SDK** | `DiscordSocialSdk-1.11.24259` (`discord_partner_sdk.aar`, proprietary) |

### Proprietary SDK Prerequisite

The Discord Social SDK binary is proprietary and intentionally excluded from this repository.

1. Download `DiscordSocialSdk-1.11.24259` from an authorized [Discord Developer Portal](https://discord.com/developers/applications) account.
2. Place `discord_partner_sdk.aar` at `engine/libs/discord_partner_sdk.aar` (gitignored).
3. Never commit SDK binaries, signing keystores, or credentials.

### Build & Verification Commands

```bash
# Debug unit tests, Android Lint, and Debug APK
gradle testDebugUnitTest lintDebug assembleDebug --no-daemon

# Release unit tests, Release Lint, Licensee dependency audit, and R8 release assembly
gradle testReleaseUnitTest lintRelease licenseeAndroidRelease assembleRelease --no-daemon
```

### Signed Release Builds (`release.yml`)

`app/build.gradle.kts` reads optional signing environment variables (`RELEASE_KEYSTORE_PATH`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`) and enforces production signing when `RELEASE_REQUIRE_SIGNING=true`. The [Release PresenceForge](.github/workflows/release.yml) workflow decodes GitHub Actions secrets (`RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`), verifies the APK with `apksigner`, generates `SHA256SUMS.txt`, and uploads the signed APK to the GitHub Release.

---

## Privacy & Security

PresenceForge is engineered around verifiable, source-level boundaries:

- **Zero Password / Token Harvesting:** Uses only your numeric Application ID, local Discord IPC, and optional official Discord OAuth2 PKCE (`S256`) stored locally with Android Keystore (`AES/GCM/NoPadding`).
- **Hardened Networking (`SafeImageHttpClient` & `ImageUrlValidator`):** Cleartext HTTP is disabled (`usesCleartextTraffic="false"`). Remote image fetches require HTTPS on port 443, reject URL credentials, bypass local proxies (`Proxy.NO_PROXY`), enforce IANA IPv4/IPv6 public-address filtering across DNS, TCP connect, and pre-TLS socket wrapping, block HTTPS-to-HTTP redirect downgrades, and cap streamed responses at 10 MB.
- **No App-Owned Backend:** Presets, rules, and preferences stay on-device (`android:allowBackup="false"` plus Android 12+ `dataExtractionRules` blocking cloud backup and device transfers). Diagnostic exports and SAF backups omit secrets, tokens, and private filesystem paths.
- **Automated License Compliance:** Every release build runs **Cash App Licensee** (`Apache-2.0` / `BSD-3-Clause` allowlist for open-source dependencies).

See [PRIVACY.md](PRIVACY.md) and [SECURITY.md](SECURITY.md) for complete details.

---

## Supported Languages (13)

English (`en`) · Tiếng Việt (`vi`) · Español (`es`) · Français (`fr`) · Italiano (`it`) · Português (`pt`) · Русский (`ru`) · 日本語 (`ja`) · 한국어 (`ko`) · 简体中文 (`zh-CN`) · हिन्दी (`hi`) · ភាសាខ្មែរ (`km`) · ລາວ (`lo`)

Key parity, placeholder integrity, and XML validity are enforced automatically on every CI run via `LocalizationConsistencyTest`.

---

## Release Status (`v1.0`)

- [x] Core Studio, Live Preview, 150 Aesthetic Templates, and 207 validated hosted assets
- [x] Official Discord Social SDK JNI bridge (adaptive callback pump), OAuth2 PKCE + IPC account tracking
- [x] Nunito default typography, 20 themes, 30 Unicode styles, 3-tier Template decorations, and live update status indicators
- [x] Automation Rules, SAF Backup v2, Android 12+ data extraction rules, Diagnostics Dashboard, and 13-locale parity
- [x] CI verification: debug/release unit tests, lint, Licensee audit, `assembleDebug`, and R8 `assembleRelease`
- [x] Production Android Keystore signing (`release.yml`), `apksigner` verification, `SHA256SUMS.txt`, and `v1.0` GitHub Release
- [ ] Physical Android device & OEM runtime verification pass + real-device screenshots

---

## Documentation

| Document | Purpose |
| :--- | :--- |
| [PRIVACY.md](PRIVACY.md) | On-device storage, Discord OAuth2/IPC, and external network flows |
| [SECURITY.md](SECURITY.md) | Security architecture, vulnerability disclosure, and secret hygiene |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Environment setup, coding conventions, and PR checklist |
| [SUPPORT.md](SUPPORT.md) | Rich Presence troubleshooting and bug reporting guide |
| [CHANGELOG.md](CHANGELOG.md) | Release history and `v1.0` release notes |
| [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) | Open-source dependency inventory and Discord Social SDK notice |
| [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) | Community standards and reporting expectations |
| [LICENSE](LICENSE) | MIT License (applies to project-owned source code) |

---

<div align="center">
  <sub>Maintained by <a href="https://github.com/Phaindcrd">Phaindcrd</a> &middot; Not affiliated with or endorsed by Discord Inc.</sub>
</div>
