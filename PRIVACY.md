<div align="center">
  <sub><a href="README.md">README</a> &nbsp;&middot;&nbsp; <a href="SECURITY.md">Security</a> &nbsp;&middot;&nbsp; <strong>Privacy</strong> &nbsp;&middot;&nbsp; <a href="CONTRIBUTING.md">Contributing</a> &nbsp;&middot;&nbsp; <a href="SUPPORT.md">Support</a> &nbsp;&middot;&nbsp; <a href="CHANGELOG.md">Changelog</a> &nbsp;&middot;&nbsp; <a href="CODE_OF_CONDUCT.md">Code of Conduct</a> &nbsp;&middot;&nbsp; <a href="THIRD_PARTY_LICENSES.md">Licenses</a></sub>
</div>

# Privacy Notice

**Project:** PresenceForge &nbsp;&middot;&nbsp; **Package:** `phaindcrd.presenceforge` &nbsp;&middot;&nbsp; **Repository:** [Phaindcrd/PresenceForge](https://github.com/Phaindcrd/PresenceForge)

> [!NOTE]
> This notice describes PresenceForge's actual data flows based on the current source code. Third-party services and SDKs operate under their own privacy policies and terms.

---

## Data Flow Overview

| Data Category | Storage / Destination | User Control |
| :--- | :--- | :--- |
| **Presets, rules, preferences** | On-device Room DB (`presenceforge.db`) & DataStore (`presenceforge_prefs`) | Delete in-app, clear storage, or uninstall |
| **OAuth2 PKCE tokens** (optional) | On-device Android Keystore (`AES/GCM/NoPadding`), never backed up or exported | Tap **Disconnect** in Studio or switch Application ID |
| **Rich Presence payloads** | Sent to Discord via official Discord Social SDK when you publish | Stop/Clear Presence anytime |
| **Artwork & update checks** | Direct HTTPS requests to GitHub Pages, GitHub API, Discord API/CDN, or user-entered HTTPS image URLs | Only triggered by the features you enable |
| **App-owned analytics / servers** | None | N/A |

---

## 1. Data Stored on Your Device

PresenceForge stores preferences and user-created content locally using a Room database (`presenceforge.db`) and a DataStore file (`presenceforge_prefs`). Depending on the features you use, local data may include saved Rich Presence presets, automation rules, local image references, quest-tracking items, and display preferences.

The Android manifest declares `android:allowBackup="false"`, `android:fullBackupContent="@xml/backup_rules"`, and `android:dataExtractionRules="@xml/data_extraction_rules"`. Together, these block standard Android cloud/ADB backups and Android 12+ device-to-device transfers of private storage, Room databases, and encrypted OAuth preferences, though they cannot guarantee protection against every form of rooted or physical device-level access.

---

## 2. Discord Rich Presence & Account Tracking

When you publish an activity, PresenceForge transmits your configured activity fields to Discord through the official **Discord Social SDK** (`Client::UpdateRichPresence`). Depending on your settings, this may include activity name, details, state, timestamps, artwork keys or public HTTPS URLs, party details, and button labels or URLs.

To display which Discord account is active (`DisplayName`, `@username`, masked numeric ID, and Discord profile avatar URL), PresenceForge uses two official mechanisms:

1. **Local Discord IPC / Gateway User:** While a session is live, PresenceForge queries `Client::GetCurrentUserV2()` (when OAuth2-authenticated) or `Client::GetDiscordClientConnectedUser` over local Discord IPC.
2. **Optional Discord OAuth2 PKCE (`S256`):** If you choose **Connect Discord** in Studio, PresenceForge opens Discord's official authorization screen with redirect URI `presenceforge://oauth/callback` (`openid identify sdk.social_layer_presence` or `identify`-only), exchanges the PKCE code directly with `https://discord.com/api/v10/oauth2/token`, fetches your public profile from `https://discord.com/api/v10/users/@me`, and (when `sdk.social_layer_presence` is granted) supplies the Bearer token to the local Discord Social SDK (`Client::UpdateToken` + `Client::Connect()`) for reliable Android Rich Presence publishing. Tokens are encrypted on-device using Android Keystore (`AES/GCM/NoPadding`), are never uploaded to any app-owned server, are excluded from backup exports and logs, and are deleted immediately when you tap **Disconnect** or change Application IDs.

Discord processes received information under its own terms and privacy practices. PresenceForge never asks for your Discord password or user token.

---

## 3. Network Requests and External Services

Depending on the features you use, PresenceForge may connect over HTTPS to:

- **GitHub Releases API:** Queries `https://api.github.com/repos/Phaindcrd/PresenceForge/releases/latest` once silently after app launch (and on demand when you tap **Check for updates** in Settings) to show whether a newer version is available (bounded response size; allows up to 2 redirects strictly within `https://api.github.com` on port 443 without credentials; sends only a generic app-version `User-Agent` and no user identifiers).
- **Discord OAuth2 & Application Assets API / CDN:** Optionally connects to `https://discord.com/api/v10/oauth2/token` and `https://discord.com/api/v10/users/@me` (redirects disabled, bounded response size) when linking via OAuth2 PKCE, fetches application asset metadata from `https://discord.com/api/v10/oauth2/applications/{appId}/assets`, and loads asset previews or Discord avatars over HTTPS from `https://cdn.discordapp.com/...` via `SafeImageHttpClient`.
- **Public PresenceForge Artwork Catalog (`Phaindcrd/PresenceForge-assets` on GitHub Pages):**
 - Baseline static `tpl_*` keys render bundled Android drawable resources locally in-app and resolve to public HTTPS PNG URLs (`https://phaindcrd.github.io/PresenceForge-assets/assets/<key>.png`) when published to Discord.
 - Curated animated GIFs (`gif_*`), static anime scenes (`anime_*`), portrait avatars (`avatar_*`), legacy assets (`badge_*`, `cpk_*`), and optional `manifest.json` sync are fetched over HTTPS from `https://phaindcrd.github.io/PresenceForge-assets/` through `SafeImageHttpClient` for both in-app preview and Discord Rich Presence delivery.
- **User-Provided Image URLs (Validation & In-App Preview):**
 - *URL validation (`ImageUrlValidator`):* Sends an HTTPS `HEAD` request with redirects disabled (`instanceFollowRedirects = false`), bypassing local proxies (`Proxy.NO_PROXY`), rejecting non-public IPv4/IPv6 addresses, URL credentials, and non-443 ports, and verifying the connected peer IP before the TLS handshake.
 - *In-app remote previews (`SafeImageHttpClient` / Coil):* Loads HTTPS images on port 443 without credentials, bypassing local proxies (`Proxy.NO_PROXY`), enforcing IANA IPv4/IPv6 public-address checks during DNS resolution, TCP connect, and pre-TLS socket wrapping, blocking HTTPS-to-HTTP downgrade redirects, re-validating every HTTPS redirect target, and capping responses at 10 MB (both declared `Content-Length` and streamed body). Local `file://` rendering is restricted to app-private `library_images` and `local_covers` directories; external `content://` and unowned `file://` URIs are blocked.
- **External Browser Links:** Optional documentation links, external image searches, and the optional Easter egg link open in your device's browser or target app, governed by that app's policies.

External services may receive standard technical request metadata such as your IP address, headers, requested URL, and timestamp under their respective privacy policies.

---

## 4. Optional Device Permissions

- **Notification Access (Media Monitoring):** Optional. When enabled for Now Playing / media automation rules, PresenceForge reads active media-session metadata (track title, artist, album, duration, playback state) and may include selected fields in your published Rich Presence. Revocable anytime in Android Settings.
- **Usage Access (`PACKAGE_USAGE_STATS`):** Optional. When enabled for foreground-app automation rules, PresenceForge queries usage statistics to identify the active foreground app. Automation templates may also read local battery percentage, charging state, and connected audio-output devices for variables (`{battery}`, `{charging}`, `{app}`, `{track}`, `{artist}`). Revocable anytime in Android Settings.

---

## 5. Analytics, Retention & Contact

- **No App-Owned Backend or Analytics:** PresenceForge operates with no developer-owned backend server or custom analytics SDK. To review bundled third-party components and licenses, see [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md).
- **Retention & Deletion:** On-device data remains until you delete it in-app, clear app data, or uninstall PresenceForge. Data transmitted to Discord or external services is governed by their retention policies.
- **Questions:** Contact the maintainer via [Phaindcrd/PresenceForge](https://github.com/Phaindcrd/PresenceForge). Never post passwords, tokens, or sensitive personal data in public issues.
