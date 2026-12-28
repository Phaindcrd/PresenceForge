# Privacy Notice

**Project:** PresenceForge  
**Package:** `phaindcrd.presenceforge`  
**Repository:** https://github.com/Phaindcrd/PresenceForge

This notice describes the app's intended data flows based on the available source code. Third-party services and SDKs operate under their own privacy policies.

---

## 1. Data Stored on Your Device

PresenceForge uses local storage for preferences and app data, including a Room database (`presenceforge.db`) and a DataStore preferences file (`presenceforge_prefs`).

Depending on the features you use, local data may include saved Rich Presence presets, automation rules, image references, quest-tracking data, and display preferences.

The Android manifest sets `android:allowBackup="false"`. This setting does not guarantee protection against every form of device-level access or data exposure.

## 2. Discord Rich Presence & Account Tracking

When you publish an activity, PresenceForge sends configured activity fields to Discord through its Discord Social SDK integration (`Client::UpdateRichPresence`). Depending on your configuration, these may include activity name, details, state, timestamps, artwork keys or public HTTPS URLs, party information, and button labels or URLs.

To display which Discord account is active (`DisplayName`, `@username`, masked numeric ID, and Discord profile avatar URL), PresenceForge supports two official mechanisms:

1. **Local Discord IPC / Gateway User:** When a session is live, PresenceForge queries `Client::GetCurrentUserV2()` (when authenticated via OAuth2) or `Client::GetDiscordClientConnectedUser` over local Discord IPC.
2. **Optional Discord OAuth2 PKCE (`S256`, `openid identify sdk.social_layer_presence` or `identify`-only):** If you choose **Connect Discord** in Studio, PresenceForge opens Discord's official authorization screen with redirect URI `presenceforge://oauth/callback`, exchanges the PKCE code directly with `https://discord.com/api/v10/oauth2/token`, fetches your public profile from `https://discord.com/api/v10/users/@me`, and (when `sdk.social_layer_presence` is granted) supplies the Bearer token to the local Discord Social SDK (`Client::UpdateToken` + `Client::Connect()`) so Rich Presence publishes reliably on Android. OAuth tokens are encrypted on-device with Android Keystore (`AES/GCM/NoPadding`) inside app-private storage (`android:allowBackup="false"`), are never uploaded to any app-owned server, are never written into backup exports, and are deleted immediately when you tap **Disconnect** or switch Application IDs.

Discord processes information it receives under its own terms and privacy practices. PresenceForge cannot control how Discord handles information after transmission.

The documented workflow never asks for your Discord password or user token.

## 3. Network Requests and External Services

Depending on the features you use, PresenceForge may connect to:

- **GitHub Releases API:** Checks `https://api.github.com/repos/Phaindcrd/PresenceForge/releases/latest` for the latest published release (bounded response size; allows up to 2 redirects strictly within `https://api.github.com` on the default HTTPS port without URL credentials). The request includes an app-version `User-Agent`.
- **Discord OAuth2 & Application Assets API / CDN:** Optionally connects to `https://discord.com/api/v10/oauth2/token` and `https://discord.com/api/v10/users/@me` (redirects disabled, bounded response size) when you link your Discord account via OAuth2 PKCE, retrieves application asset metadata from `https://discord.com/api/v10/oauth2/applications/{appId}/assets`, and loads asset previews or verified Discord avatars over HTTPS from `https://cdn.discordapp.com/...` through `SafeImageHttpClient`.
- **Public PresenceForge artwork & animated GIF catalog (`Phaindcrd/PresenceForge-assets` on GitHub Pages):**
  - Baseline static `tpl_*` keys render bundled Android drawable resources locally without network requests in-app, and resolve to public HTTPS PNG URLs (`https://phaindcrd.github.io/PresenceForge-assets/assets/<key>.png`) when published to Discord.
  - Curated animated anime & chibi GIFs (`gif_*`), static anime scenes (`anime_*`), natural anime character portrait avatars (`avatar_*`), legacy badges/frames (`badge_*`, `cpk_*`), and optional catalog sync (`manifest.json`) are fetched over HTTPS from `https://phaindcrd.github.io/PresenceForge-assets/` through `SafeImageHttpClient` for both in-app preview and Discord Rich Presence delivery.
  - Those external requests are governed by GitHub's and Discord's privacy policies.
- **User-provided image URLs (validation and in-app preview):**
  - *URL validation:* Sends an HTTPS `HEAD` request with redirects disabled (`instanceFollowRedirects = false`), bypassing local proxies (`Proxy.NO_PROXY`), rejecting non-public IPv4/IPv6 addresses, URL credentials, and non-443 ports, and verifying the connected peer IP before the TLS handshake.
  - *In-app remote image previews (Coil):* Loads HTTPS images on standard port 443 without URL credentials, bypassing local proxies (`Proxy.NO_PROXY`), enforcing IANA IPv4/IPv6 public-address checks during DNS lookup, TCP socket connect, and pre-TLS socket wrapping, blocking HTTPS-to-HTTP downgrade redirects, re-validating every HTTPS redirect target, and capping image responses at 10 MB (both declared `Content-Length` and streamed body). Local `file://` rendering is restricted to app-private `library_images` and `local_covers` directories; external `content://` and unowned `file://` URIs are blocked.
- **External image-search websites:** Image-search actions may open third-party search pages in your browser.
- **YouTube:** The optional Easter egg can open a YouTube link in an external app or browser. Any subsequent network activity is handled by that app or browser.

These services may receive technical information such as your IP address, request headers, requested URL, and request time. Their own privacy policies and terms apply.

## 4. Optional Media Access

If you enable Android Notification Access and use media-monitoring features, PresenceForge reads metadata exposed by active media sessions (such as track title, artist, album, artwork reference, duration, and playback position). If you enable a Now Playing or automation rule that publishes this information, selected metadata may be sent to Discord as part of your Rich Presence activity. You can revoke Notification Access at any time in Android Settings.

## 5. Usage Access and Device Context

If you enable Android Usage Access (`PACKAGE_USAGE_STATS`) for PresenceForge, the app queries usage statistics to identify a recently used app for foreground-app automation rules. Automation features can also read battery percentage, charging state, connected audio-output devices, and active media-session metadata for template variables (`{battery}`, `{charging}`, `{app}`, `{track}`, `{artist}`). You can review or revoke Usage Access at any time in Android Settings.

## 6. Analytics and App-Owned Servers

PresenceForge does not include an app-owned backend server or custom analytics SDK. This notice does not establish that every bundled third-party component is free of telemetry; review the app's dependencies and third-party notices in [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) if you need to assess telemetry in a particular build.

## 7. Data Retention and Deletion

App data stored locally remains on your device until you delete it in-app, clear app storage, or uninstall PresenceForge. Data already sent to Discord or another external service is subject to that service's retention and deletion policies.

## 8. Contact and Changes

For privacy questions or concerns, contact the maintainer through the project's GitHub repository. Do not post passwords, tokens, private account information, or other sensitive data in public issues.
