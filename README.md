<div align="center">

<img src="docs/assets/presenceforge-logo.png" alt="PresenceForge App Logo" width="88" height="88" />

<h1>PresenceForge</h1>

<p><strong>Custom Discord Rich Presence Studio for Android</strong></p>

<p>
  <a href="https://github.com/Phaindcrd/PresenceForge/releases/download/v1.0.0/PresenceForge-v1.0.0-universal.apk">
    <img src="https://img.shields.io/badge/Download_Stable-v1.0.0-16A34A?style=for-the-badge&logo=android&logoColor=white" alt="Download PresenceForge v1.0.0 Stable APK" />
  </a>
  &nbsp;
  <a href="https://github.com/Phaindcrd/PresenceForge/releases/tag/v1.1.0-alpha1">
    <img src="https://img.shields.io/badge/Early_Preview-v1.1.0--alpha1-D97706?style=for-the-badge&logo=android&logoColor=white" alt="PresenceForge v1.1.0-alpha1 Pre-release" />
  </a>
</p>

<p>
  <a href="https://github.com/Phaindcrd/PresenceForge/actions/workflows/build-apk.yml"><img src="https://github.com/Phaindcrd/PresenceForge/actions/workflows/build-apk.yml/badge.svg?branch=main" alt="Android CI" /></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B%20(API%2024--35)-111111?style=flat-square&labelColor=27272A" alt="Android 7.0+ (API 24-35)" />
  <img src="https://img.shields.io/badge/Kotlin-2.1.0-111111?style=flat-square&labelColor=27272A" alt="Kotlin 2.1.0" />
  <a href="LICENSE"><img src="https://img.shields.io/badge/License-MIT-111111?style=flat-square&labelColor=27272A" alt="License: MIT" /></a>
</p>

<p>
  <a href="#screenshots">Screenshots</a> &nbsp;&middot;&nbsp;
  <a href="#install">Install</a> &nbsp;&middot;&nbsp;
  <a href="#quick-start">Quick Start</a> &nbsp;&middot;&nbsp;
  <a href="#capabilities">Capabilities</a> &nbsp;&middot;&nbsp;
  <a href="#privacy--security">Privacy &amp; Security</a> &nbsp;&middot;&nbsp;
  <a href="#for-developers">Developers</a>
</p>

<br/>

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/presenceforge-banner-dark.png">
  <source media="(prefers-color-scheme: light)" srcset="docs/assets/presenceforge-banner-light.png">
  <img alt="PresenceForge - Custom Discord Rich Presence Studio for Android" src="docs/assets/presenceforge-banner-dark.png" width="100%">
</picture>

</div>

---

## Overview

**PresenceForge** (`phaindcrd.presenceforge`, Stable **`v1.0.0`** · Early Preview **`v1.1.0-alpha1`**) is an open-source Android app for designing, previewing, and publishing custom **Discord Rich Presence** directly from your phone.

Built on the official **Discord Social SDK** (`1.11.24259`) via native JNI (`:engine`), PresenceForge connects through official **Discord OAuth2 PKCE (`S256`)** or local Discord IPC - without ever asking for your Discord password, cookies, or user token.

---

## Screenshots

<div align="center">
<table>
  <tr>
    <td align="center" width="20%">
      <img src="docs/screenshots/studio-live-preview.jpg" alt="PresenceForge Studio with live Discord Rich Presence popout preview" width="190" /><br/>
      <sub><b>Studio &amp; Live Preview</b></sub>
    </td>
    <td align="center" width="20%">
      <img src="docs/screenshots/library-templates.jpg" alt="PresenceForge Template Library with category filters and Unicode decoration styles" width="190" /><br/>
      <sub><b>Template Library</b></sub>
    </td>
    <td align="center" width="20%">
      <img src="docs/screenshots/template-preview.jpg" alt="PresenceForge interactive Template Preview modal with Unicode style switcher" width="190" /><br/>
      <sub><b>Template Preview</b></sub>
    </td>
    <td align="center" width="20%">
      <img src="docs/screenshots/settings-appearance.jpg" alt="PresenceForge Settings showing Discord Social SDK, AMOLED Black theme, and Nunito font" width="190" /><br/>
      <sub><b>SDK &amp; Appearance</b></sub>
    </td>
    <td align="center" width="20%">
      <img src="docs/screenshots/about-screen.jpg" alt="PresenceForge About screen displaying release metadata and capabilities" width="190" /><br/>
      <sub><b>About &amp; Runtime</b></sub>
    </td>
  </tr>
</table>
</div>

---

## Install

Everything is pre-built and signed - no extra files, terminal commands, or manual setup required:

1. **Download:** Tap [**Download PresenceForge v1.0.0 Stable (.apk)**](https://github.com/Phaindcrd/PresenceForge/releases/download/v1.0.0/PresenceForge-v1.0.0-universal.apk) for the stable release, try the early [**v1.1.0-alpha1 Pre-release**](https://github.com/Phaindcrd/PresenceForge/releases/tag/v1.1.0-alpha1), or browse the [**Releases page**](https://github.com/Phaindcrd/PresenceForge/releases).
2. **Install:** Open the downloaded `.apk` file and tap **Install**. If Android prompts, allow your browser or Files app to install apps.
3. **Launch:** Open PresenceForge and follow the in-app setup guide.

> [!TIP]
> **About Google Play Protect during installation:**
> Because PresenceForge is distributed directly on GitHub rather than through Google Play, Play Protect may show a one-time **"Scan app"** or **"Unrecognized developer"** check.
> Tap **Scan app** (Google scans the APK in seconds) or **More details &rarr; Install anyway**. PresenceForge is 100% open-source, signed with modern APK Signature Scheme v2/v3, contains zero ads or analytics, and never requests SMS, contacts, location, or Accessibility permissions.

<details>
<summary>Optional: APK signing certificate &amp; checksum verification (for advanced users)</summary>

- Official release builds include `SHA256SUMS.txt` on the [Releases page](https://github.com/Phaindcrd/PresenceForge/releases).
- Official signing certificate SHA-256 fingerprint:
  ```text
  83:F2:40:C0:1D:0E:12:22:C0:E9:73:04:A5:5C:77:76:36:10:D6:5F:06:D3:83:4F:A5:5E:55:C0:E8:4F:27:48
  ```

</details>

---

## Quick Start

1. **Create a Discord Application** in the [Discord Developer Portal](https://discord.com/developers/applications) and copy its numeric **Application ID**.
2. **Paste your Application ID** in **Settings &rarr; Discord Application** (tap the built-in guide inside Settings if you need step-by-step instructions).
3. **Connect Discord** (recommended for reliable Android publishing & account tracking): tap **Connect Discord** in **Studio** and follow the 3-step in-app guide to add `presenceforge://oauth/callback`, enable **Public Client**, and sign in with Discord OAuth2 PKCE (`S256`).
4. **Pick a Template & Publish:** Choose from 30 curated templates in **Library** or craft your own custom presence in **Studio**, then tap **Publish**.

> [!IMPORTANT]
> **Discord visibility requirement:** Discord displays Rich Presence only when your account status is not set to **Invisible** and **Activity Privacy** is enabled in Discord Settings.

---

## Capabilities

| Area | Implemented Behavior |
| :--- | :--- |
| **Presence Composer (Studio)** | 4-card collapsible editor covering Activity Types (`Playing`, `Listening`, `Watching`, `Competing`, plus optional experimental modes), searchable GIF & Static Artwork / Small Picture pickers with origin badges, coalesced undo/redo history, Text Styling, Timers (`Elapsed`, `Countdown`, `Looping`, `Exact Start/End`), Buttons, Party slots, Platform mask, interactive 3-step OAuth2 Connect Discord guide, and live payload inspector. |
| **Live Discord Preview** | Real-time Discord profile popout, member list, and Friends/DM previews with pixel-aligned large/small artwork compositing, verified account badge (`DisplayName`, `@username`, avatar), live elapsed/remaining timer, stable status badges (`LIVE`, `EDITED`, `SYNCING`, `PAUSED`, `ERROR`, `PREVIEW`), retryable artwork preview, and explicit distinction between local SDK acknowledgement and Discord client display. |
| **Text Style & Symbols** | **14** Unicode font styles (`Bold`, `Italic`, `Bold Italic`, `Serif Bold`, `Serif Italic`, `Script`, `Fraktur`, `Bold Fraktur`, `Double-Struck`, `Mono`, `Small Caps`, `Fullwidth`, `Circled`, `Squared`), **12** Aura presets, quick transforms (`UPPER`, `lower`, `Title`, `S p a c e d`), lossless plain-text reset, **20** aesthetic frames, **14** dividers, and **133** categorized symbols & kaomoji. |
| **Preset Hub & 30 Curated Templates** | **30** curated, zero-reuse standout templates (60 unique artworks across large & small images, zero overlap) balanced across **15** categories (Gaming, Music, Fine Art, Cinema, Books, Minimalist, Retro, Anime, Cybercore, Lo-Fi, Gothic, and more), plus **217 validated public assets** (132 authentic static PNGs + 85 animated GIFs, zero synthetic placeholder icons) on [`Phaindcrd/PresenceForge-assets`](https://github.com/Phaindcrd/PresenceForge-assets), 3-tier Unicode Decoration Styles (`Clean`, `Styled`, `Maximalist`), saved presets, folders, favorites, sorting, search, QR sharing, and single-preset SAF `.json` export/import with non-destructive Import Preview validation. |
| **Weekly Presence Scheduler** | Priority-based Auto Presence rules with weekly day-of-week schedules, cross-midnight rollover, DST-safe next-transition labels, overlap indicators, WorkManager boundary wakeups, boot & timezone rescheduling, Now Playing integration, and a persistent 30-entry Execution History view. |
| **Advanced Quest Companion** | Local-first, policy-compliant 4-section Quest workspace (`Quests`, `Plan`, `Health`, `Orbs`) strictly isolated from Rich Presence publishing: structured requirement analyzer, step-by-step workflow engine, honest local activity/timer monitor (requiring manual Discord verification and never auto-claiming or faking Quest progress), multi-quest planner, `CONFIRMED` / `POSSIBLE` / `UNKNOWN` failure diagnostics, and local JSON/CSV export & import. |
| **Presence Inspector, Backup & Diagnostics** | Live publish-lifecycle overview, actionable troubleshooting hints, streamlined Diagnostics health checks, filterable 200-entry redacted event log, transactional SAF v2 JSON backup/restore (`MERGE` / `REPLACE` with strict ID remapping and lossless v5 Quest fields), and live GitHub Releases update indicator. |
| **Performance, Customization & Locales** | 160 MB Coil GIF disk cache, adaptive JNI callback pump (`0ms` wake-up, `6ms` active / `32ms` idle), **5-tab navigation** (`Studio`, `Library`, `Schedule`, `Quests`, `Settings`), **20** dark/light/AMOLED color themes, **10** built-in font families with **Nunito** default, smooth UI Scale & Corner Radius sliders, reduced-motion compliance, and full **13-language** localization. |

---

## Privacy & Security

PresenceForge is engineered around verifiable, source-level boundaries:

- **Zero Password or Token Harvesting:** Uses only your numeric Application ID, local Discord IPC, and optional official Discord OAuth2 PKCE (`S256`) encrypted on-device with Android Keystore (`AES/GCM/NoPadding`, randomized IVs, `Cache-Control: no-store`, `useCaches = false`).
- **Hardened Networking (`SafeImageHttpClient` & `ImageUrlValidator`):** Cleartext HTTP is disabled (`usesCleartextTraffic="false"`). Remote image fetches require HTTPS port 443, reject URL credentials, bypass local proxies (`Proxy.NO_PROXY`), enforce IANA IPv4/IPv6 public-address checks across DNS, TCP connect, and pre-TLS socket wrapping, block HTTPS-to-HTTP redirect downgrades, and cap streamed responses at 10 MB.
- **App & Intent Isolation:** Modern **APK Signature Scheme v2 + v3** (legacy v1 disabled), StrandHogg `taskAffinity=""` protection, `SafeBrowserLauncher` enforcing strict HTTPS + `CATEGORY_BROWSABLE`, OAuth Recents-replay protection, Android 12+ `dataExtractionRules` + `allowBackup="false"`, and release `Log.v/d` stripping.
- **No App-Owned Backend & Audited Dependencies:** Zero telemetry or developer servers. Every release build passes **Cash App Licensee** (`Apache-2.0` / `BSD-3-Clause` allowlist for open-source dependencies).

See [PRIVACY.md](PRIVACY.md) and [SECURITY.md](SECURITY.md) for complete details.

---

## Supported Languages (13)

English (`en`) · Tiếng Việt (`vi`) · Español (`es`) · Français (`fr`) · Italiano (`it`) · Português (`pt`) · Русский (`ru`) · 日本語 (`ja`) · 한국어 (`ko`) · 简体中文 (`zh-CN`) · हिन्दी (`hi`) · ភាសាខ្មែរ (`km`) · ລາວ (`lo`)

Key parity, placeholder integrity, and XML validity are enforced automatically on every CI run via `LocalizationConsistencyTest`.

---

## For Developers

```text
PresenceForge
├── app/                     # Jetpack Compose UI, Hilt DI, Room DB (v5), DataStore, Services, Workers
│   ├── data/                # Room entities/DAOs + lossless MIGRATION_4_5, DataStore prefs
│   ├── domain/              # Composer, Preset Hub, Scheduler specs, Template catalog, Quest engines, URL validator, OAuth2 PKCE, Backup v2
│   ├── service/             # PresenceKeeperService, PresenceSessionController, AutomationCoordinator, QuestTimerService, MediaMonitor, Quick Tile
│   ├── worker/              # PresenceScheduleWorker (WorkManager boundary wakeups)
│   └── ui/                  # Studio, Library, Schedule (Auto), Quests, Settings & Inspector, LivePreview, StartingScreen
├── engine/                  # Native JNI wrapper & Discord Social SDK bridge
│   ├── src/main/cpp/        # CMake + discord_jni.cpp (adaptive callback pump & Rich Presence marshalling)
│   └── src/main/java/       # BuiltInArtworkUrlResolver, DiscordAssetSanitizer, DiscordSdkAndroidBridge
└── tools/assets-pipeline/   # Manifest validator & baseline manifest for PresenceForge-assets
```

<details>
<summary>Build from source (Toolchain, proprietary Discord Social SDK, and Gradle commands)</summary>

### Toolchain Requirements

| Component | Version |
| :--- | :--- |
| **JDK** | `17` |
| **Gradle / AGP / Kotlin** | `8.10.2` / `8.7.3` / `2.1.0` |
| **Android SDK** | Platform `35` · Build Tools `35.0.0` (`minSdk 24`, `targetSdk 35`) |
| **Android NDK / CMake** | `27.0.12077973` / `3.22.1` |
| **Discord Social SDK** | `DiscordSocialSdk-1.11.24259` (`discord_partner_sdk.aar`, proprietary) |

### Proprietary SDK Prerequisite

The Discord Social SDK binary is proprietary and excluded from this repository.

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

Official releases are built and signed automatically via [Release PresenceForge](.github/workflows/release.yml) using scoped GitHub Actions secrets (`RELEASE_KEYSTORE_*`), verified with `apksigner` (APK Signature Scheme v2 + v3), and published with `SHA256SUMS.txt`.

</details>

---

## Documentation

| Document | Purpose |
| :--- | :--- |
| [PRIVACY.md](PRIVACY.md) | On-device storage, Discord OAuth2/IPC, and external network flows |
| [SECURITY.md](SECURITY.md) | Security architecture, vulnerability disclosure, and secret hygiene |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Environment setup, coding conventions, and PR checklist |
| [SUPPORT.md](SUPPORT.md) | Rich Presence troubleshooting, Play Protect notes, and bug reporting |
| [CHANGELOG.md](CHANGELOG.md) | Release history (`v1.0.0` stable & `v1.1.0-alpha1` pre-release) |
| [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) | Open-source dependency inventory and Discord Social SDK notice |
| [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) | Community standards and reporting expectations |
| [LICENSE](LICENSE) | MIT License (applies to project-owned source code) |

---

<div align="center">
  <sub>Maintained by <a href="https://github.com/Phaindcrd">Phaindcrd</a> &middot; Not affiliated with or endorsed by Discord Inc.</sub>
</div>
