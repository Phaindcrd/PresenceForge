<div align="center">
  <img src="docs/assets/presenceforge-banner.svg" alt="PresenceForge — Native Android Discord Rich Presence Studio (conceptual banner)" width="100%" />

  <br />
  <br />

  <p>
    <img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" alt="PresenceForge app icon" width="52" height="52" />
  </p>

  <h1>✦ PresenceForge ✦</h1>

  <p>
    <strong>Native Android studio for crafting, animating, and automating Discord Rich Presence.</strong>
  </p>

  <p>
    Built with Kotlin 2.1, Jetpack Compose Material 3, Room, DataStore, and a C++17 JNI bridge to the official Discord Social SDK <code>1.11.24259</code>.
  </p>

  <p>
    <a href="https://github.com/Phaindcrd/PresenceForge/actions/workflows/build-apk.yml">
      <img src="https://github.com/Phaindcrd/PresenceForge/actions/workflows/build-apk.yml/badge.svg" alt="PresenceForge CI" />
    </a>
    <a href="LICENSE">
      <img src="https://img.shields.io/badge/License-MIT-5865F2.svg?style=flat" alt="MIT License" />
    </a>
    <img src="https://img.shields.io/badge/Android-7.0%E2%80%9315%20(API%2024%E2%80%9335)-3DDC84.svg?style=flat" alt="Android 7.0 to 15 (API 24-35)" />
    <img src="https://img.shields.io/badge/Templates-130%20%C2%B7%2061%20Anime%20GIFs-A855F7.svg?style=flat" alt="130 Curated Templates with 61 Animated Anime GIFs" />
    <img src="https://img.shields.io/badge/Locales-13%20Languages-22D3EE.svg?style=flat" alt="13 Supported Locales" />
  </p>

  <p>
    <a href="#features">Features</a> ·
    <a href="#discord-account-tracking">Account Tracking</a> ·
    <a href="#installation">Installation</a> ·
    <a href="#quick-start">Quick Start</a> ·
    <a href="#code--architecture">Code &amp; Architecture</a> ·
    <a href="#privacy--security">Privacy &amp; Security</a> ·
    <a href="#build-from-source">Build from Source</a> ·
    <a href="#faq--troubleshooting">FAQ</a> ·
    <a href="CONTRIBUTING.md">Contributing</a>
  </p>
</div>

---

## Overview

**PresenceForge** (`phaindcrd.presenceforge`, target `v1.0` / `versionCode 1`) is an open-source Android application for designing, previewing, and publishing custom Discord Rich Presence activities directly on-device. Instead of requiring a desktop client or asking for your Discord password or user token, PresenceForge uses the official **Discord Social SDK** — authenticating over official **Discord OAuth2 PKCE (`S256`, `openid identify sdk.social_layer_presence`)** for reliable Android gateway Rich Presence & real profile tracking, with an automatic `identify`-only and local Discord RPC fallback.

> [!NOTE]
> **Pre-release status:** No official production-signed GitHub Release APK or Google Play listing has been published yet. The [PresenceForge CI workflow](https://github.com/Phaindcrd/PresenceForge/actions/workflows/build-apk.yml) continuously validates debug and release unit tests, Android Lint, Cash App Licensee, `assembleDebug`, and R8 `assembleRelease` (signed with the debug keystore until production signing is configured).

---

## Features

<table>
  <tr>
    <td width="50%" valign="top">
      <h3>✦ Deep Rich Presence Studio &amp; Live Preview</h3>
      Starts ready to publish with an animated default Rich Presence template (<code>✦ PresenceForge ✦</code> with natural anime avatar) and lets you customize activity type, name, details, state, clickable URLs, visual Large/Small Artwork pickers (with 1-tap swap), inline Unicode Text Style &amp; Symbols, Live Variables, Supported Platforms toggles, party size/privacy/join secret, timestamps (count-up, countdown, start/end, looping), 2 buttons, and a live Payload Inspector.
    </td>
    <td width="50%" valign="top">
      <h3>◈ Streamlined Library · 130 Templates &amp; 61 Anime GIFs</h3>
      Focused 2-tab Library (<strong>Presets</strong> &amp; <strong>Templates</strong>) with search, category chips, favorites, JSON/QR sharing, and Clean/Medium/Expressive Unicode decoration. Includes <strong>130 curated templates across 12 aesthetic categories</strong> backed by <strong>61 unique animated anime &amp; chibi GIFs</strong> (marked with a clean borderless corner <code>GIF</code> indicator), <strong>16 high-clarity static anime PNGs</strong>, and <strong>20 natural anime character portrait avatars</strong> hosted in <a href="https://github.com/Phaindcrd/PresenceForge-assets">Phaindcrd/PresenceForge-assets</a>.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>☾ Verified Discord Account &amp; Gateway Rich Presence</h3>
      Combines official <strong>Discord OAuth2 PKCE (<code>S256</code>, <code>openid identify sdk.social_layer_presence</code>)</strong> with <code>Client::UpdateToken</code> + <code>Client::Connect()</code> + <code>Client::GetCurrentUserV2()</code> (and local IPC <code>GetDiscordClientConnectedUser</code> fallback) so Android devices reliably publish real Discord Rich Presence and display your real <strong>Display Name</strong>, <strong><code>@username</code></strong>, <strong>masked User ID</strong>, and <strong>animated/static Discord CDN avatar</strong>. OAuth tokens are encrypted on-device with Android Keystore AES-256-GCM.
    </td>
    <td width="50%" valign="top">
      <h3>⚡ Background Keeper &amp; Clean Settings</h3>
      Foreground keeper service with Quick Settings tile, Glance home-screen widget, boot-restore toggle, and deterministic session state machine with latest-wins publish coalescing. Streamlined Settings focused on Discord Application ID (with auto-collapsed guide), appearance, customization, updates, backup/restore, streamlined Health Check, and About.
    </td>
  </tr>
  <tr>
    <td width="50%" valign="top">
      <h3>🩺 Streamlined Health Check &amp; SAF Backup v2</h3>
      Compact Compatibility &amp; Health Check showing only essential device/SDK statuses (<code>OK</code> / <code>Warning</code> / <code>Error</code> / <code>Unknown</code>) and a bounded 200-entry redacted log. Schema v2 JSON backup/restore via Android Storage Access Framework with transactional <code>MERGE</code> / <code>REPLACE</code> conflict strategies and strict ID remapping.
    </td>
    <td width="50%" valign="top">
      <h3>🎨 Theming, Motion &amp; 13 Locales</h3>
      Light, Dark, and System theme modes with <strong>20 curated palettes</strong>, custom typography, UI scale &amp; corner radius controls, reduced-motion compliance, display refresh-rate targets, and full verified localization across <strong>13 locales</strong> (<code>en</code>, <code>vi</code>, <code>es</code>, <code>fr</code>, <code>hi</code>, <code>it</code>, <code>ja</code>, <code>km</code>, <code>ko</code>, <code>lo</code>, <code>pt</code>, <code>ru</code>, <code>zh-rCN</code>).
    </td>
  </tr>
</table>

---

## Discord Account Tracking

Unauthenticated Android RPC via the Discord Social SDK can fail to bind or omit the logged-in user handle over local Android IPC. PresenceForge solves this honestly without ever asking for a Discord password or user token:

| State | Source of Truth | What PresenceForge Shows |
| --- | --- | --- |
| **Verified (SDK Gateway / IPC)** | Official `Client::GetCurrentUserV2()` or `Client::GetDiscordClientConnectedUser` | Discord profile avatar (`Gif`/`Png` CDN URL), `DisplayName (@username)`, privacy-masked ID (`ID 1234…5678`), and manual **Refresh** button |
| **Verified (OAuth2 PKCE)** | Official Discord OAuth2 (`S256`, `openid identify sdk.social_layer_presence` or `identify`, `GET /api/v10/users/@me`) | Real Discord avatar (animated Nitro `.gif`, static `.png`, or default embed avatar), `DisplayName (@username)`, masked ID, **Refresh**, and **Disconnect** controls |
| **Loading** | Active IPC lookup or OAuth2 token exchange | Compact progress indicator without flickering across rapid edits |
| **Unavailable / Unlinked** | Neither SDK IPC nor OAuth2 is verified yet | Honest status notice with one-tap **Connect Discord** (guided OAuth2 PKCE dialog) and **Refresh** |
| **Simulated** | No proprietary SDK AAR bundled | Explicit simulation notice—never disguised as a real Discord account |

---

## Screenshots & Preview

Real-device screenshots of the Material 3 interface have not yet been captured and committed to the repository. The header graphic above is a **stylized vector SVG banner**—not a screenshot of a released build.

Planned real-device captures prior to tagging `v1.0.0`:

- **Studio, Live Preview & OAuth2 Discord Account Tracker** (AMOLED Black + Light mode)
- **2-Tab Library (Presets & 130 Animated Anime GIF Templates with Minimal Corner `GIF` Text & Anime Avatars)**
- **Streamlined Health Check, SAF Backup Preview & About**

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
3. **Connect Discord *(recommended on Android for real RP & avatar)*:** In **Discord Developer Portal**, add Redirect URI `presenceforge://oauth/callback` under **OAuth2 &rarr; Redirects**, turn ON **Public Client** under **OAuth2 &rarr; General**, and enable **Discord Social SDK**; then tap **Connect Discord** in **Studio** to authenticate via official OAuth2 PKCE (`openid identify sdk.social_layer_presence`, or choose **Profile only (`identify`)**).
4. **Design & publish:** Open **Studio** (pre-loaded with the default animated PresenceForge template, or pick any of the **130 templates** in **Library**), customize artwork, text style, and advanced RP options, check **Live Preview**, and enable **Show Rich Presence**.

---

## Permissions & Integrations

PresenceForge requests only permissions tied to implemented features and explicitly strips unused audio/Bluetooth permissions inherited from the native SDK (`RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`, `BLUETOOTH`, `BLUETOOTH_CONNECT` via `tools:node="remove"` in `AndroidManifest.xml`).

| Permission / Access | Scope | Purpose |
| --- | --- | --- |
| `INTERNET`, `ACCESS_NETWORK_STATE` | Required | HTTPS image validation/previews, public `PresenceForge-assets` artwork/GIF catalog, Discord OAuth2 (`openid identify sdk.social_layer_presence`) & Portal asset metadata, GitHub Releases update checks |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE` | Required for keepalive | Maintains active Rich Presence session while backgrounded |
| `POST_NOTIFICATIONS` | Optional (Android 13+) | Displays foreground service keepalive status and quick actions |
| `RECEIVE_BOOT_COMPLETED` | Optional (user toggle) | Restores Rich Presence after device restart when boot-restore is enabled |
| **Notification Listener** | Optional (Android Settings) | Reads active media metadata (`{track}`, `{artist}`) for media variables when enabled |
| `PACKAGE_USAGE_STATS` (**Usage Access**) | Optional (Android Settings) | Detects foreground app (`{app}`) when foreground context is enabled |

### Discord Integration & Limits

- PresenceForge connects via the official **Discord Social SDK** (`1.11.24259`) C++17 JNI layer (`:engine`) using authenticated gateway (`UpdateToken` + `Connect`) with local `com.discord` RPC fallback.
- **Activity type constraints:** `Streaming` (no top-level `stream_url` in `discordpp::Activity`), `CustomStatus`, and `HangStatus` have Discord SDK/client limitations and may be coerced or ignored by Discord.
- **External artwork, animated GIFs & anime avatars:** Built-in keys (`gif_*`, `anime_*`, `avatar_*`, `badge_*`, `tpl_*`, `cpk_*`) resolve to public HTTPS URLs on `https://phaindcrd.github.io/PresenceForge-assets/assets/` at the Discord SDK payload boundary; local device paths (`file://`, `content://`) are strictly stripped before reaching Discord.

---

## Privacy & Security

PresenceForge is engineered with defense-in-depth defaults:

- **Local-first storage:** Presets, rules, quests, and preferences are stored locally in Room (`presenceforge.db`) and DataStore (`presenceforge_prefs`) with `android:allowBackup="false"`.
- **Network & SSRF hardening:** `usesCleartextTraffic="false"` and `network_security_config.xml` restrict traffic to HTTPS with system trust anchors. Both `ImageUrlValidator` (HTTPS `HEAD` validation with redirects disabled) and Coil's `SafeImageHttpClient` (used by `ManagedAsyncImage`, blocking HTTPS-to-HTTP downgrades and re-validating every HTTPS redirect hop with a 10 MB cap) enforce HTTPS port 443 without URL credentials, `Proxy.NO_PROXY`, IANA IPv4/IPv6 special-purpose non-global address filtering (RFC 6890 / RFC 8190 / RFC 9602 / RFC 9637 / RFC 9780), and connected peer-IP checks prior to TCP/TLS (`PublicAddressValidatingDns`, `PublicAddressEnforcingSocketFactory`, `PublicAddressEnforcingSslSocketFactory`).
- **Local-file isolation & log redaction:** Local `file://` rendering in `ManagedAsyncImage` is isolated to app-private `library_images` and `local_covers` directories. Backups and single-preset exports omit Application IDs, tokens, diagnostic logs, and private file paths; diagnostic logs redact tokens, secrets, URL credentials, and Android data paths.
- **Supply-chain & license hygiene:** Proprietary `discord_partner_sdk.aar` is gitignored and SHA-256 verified in CI; open-source dependencies are audited via Cash App Licensee on every PR and `main` build.

See [PRIVACY.md](PRIVACY.md) for full data-flow disclosures and [SECURITY.md](SECURITY.md) for vulnerability reporting and security scope.

---

## Code & Architecture

```text
PresenceForge/
├── app/                      # Jetpack Compose UI, Hilt DI, Room DB (v4), DataStore, Services, Glance Widget, WorkManager
│   ├── domain/               # BuiltInTemplates (103), UnicodeDecorationEngine, ArtworkManifestCatalog, AutoPresenceRuleEngine, FullBackupManager
│   ├── service/              # PresenceKeeperService, PresenceSessionController, AutomationCoordinator, MediaMonitorService
│   └── ui/                   # Studio, LivePreviewCard, Library, Auto Rules, Quests, Settings, Diagnostics, About
├── engine/                   # PresenceEngine contract, ActivityModel, BuiltInArtworkUrlResolver, DiscordAssetSanitizer, C++17 JNI (discord_jni.cpp)
├── discord_sdk/              # Conditional Gradle wrapper module included only when engine/libs/discord_partner_sdk.aar exists
├── tools/assets-pipeline/    # Zero-dependency Python manifest generator & binary PNG/GIF/WebP validator for PresenceForge-assets
└── .github/                  # CI workflow (PR + main + workflow_dispatch with private SDK SHA-256 verification)
```

Companion public artwork repository: **[Phaindcrd/PresenceForge-assets](https://github.com/Phaindcrd/PresenceForge-assets)** (`manifest.json` + 46 baseline PNGs + 2 owner-uploaded PNG frames + 18 animated GIFs served via GitHub Pages).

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

Cropped images saved in app-private storage (`local_covers` / `library_images`) can be previewed locally, but Discord's clients cannot fetch private files from your phone. To display custom artwork to other users on Discord, use one of the built-in hosted GIF/PNG presets, a public HTTPS image URL, or an asset key uploaded to your Discord Developer Portal application.

</details>

<details>
<summary><strong>Why does Discord Account Tracking occasionally show "Unavailable"?</strong></summary>

PresenceForge queries `Client::GetDiscordClientConnectedUser` over local Discord IPC and automatically retries once if Discord is still warming up. If the Discord Android app does not expose the signed-in user handle (for example, while offline or background-restricted), PresenceForge honestly reports `Unavailable` instead of guessing—tap the **Refresh** icon in Studio once Discord is active in memory.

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

PresenceForge's core Android architecture, Studio, 103-preset Aesthetic Library with live hosted GIFs, Discord Account Tracking, Auto Presence Rules, Diagnostics, SAF Backup v2, network hardening, Material 3 polish, and 13-locale localization are implemented and verified in CI. Remaining items before tagging the first official `v1.0.0` release:

- [ ] Physical-device & OEM smoke testing across Android 7.0 – 15 (foreground-service keepalive, boot restore, Discord local RPC round-trip, and live animated GIF rendering inside Discord).
- [ ] Capture and commit real-device screenshots for the README gallery.
- [ ] Configure production release signing outside the public repository.
- [ ] Publish the first signed `v1.0.0` APK on GitHub Releases.

---

## Documentation & Community Health

| Document | Purpose |
| --- | --- |
| [SECURITY.md](SECURITY.md) | Security architecture, vulnerability reporting, and secret/SDK handling policy |
| [PRIVACY.md](PRIVACY.md) | Data flows, local storage, network requests, and optional permissions |
| [CONTRIBUTING.md](CONTRIBUTING.md) | Toolchain versions, build commands, and pull-request checklist |
| [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md) | Community participation guidelines and enforcement |
| [SUPPORT.md](SUPPORT.md) | Rich Presence troubleshooting and bug-report checklist |
| [CHANGELOG.md](CHANGELOG.md) | Release history and unreleased status |
| [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) | Licensee dependency inventory and Discord Social SDK notice |

Contributions, bug reports, accessibility fixes, and localized copy improvements are welcome. Review [CONTRIBUTING.md](CONTRIBUTING.md) and [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md), or open an issue on the [GitHub Issue Tracker](https://github.com/Phaindcrd/PresenceForge/issues).

---

## License & Acknowledgements

- PresenceForge project-owned source code is licensed under the [MIT License](LICENSE).
- The **Discord Social SDK** is a separately governed proprietary component subject to the [Discord Social SDK Terms](https://support-dev.discord.com/hc/en-us/articles/30225844245271-Discord-Social-SDK-Terms) and is not covered by the MIT License.
- Open-source dependencies are tracked in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) and audited in CI via Cash App Licensee.

*Maintained by [Phaindcrd](https://github.com/Phaindcrd). PresenceForge is an independent open-source project and is not affiliated with or endorsed by Discord Inc.*
