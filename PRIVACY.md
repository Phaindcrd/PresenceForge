# Privacy Notice

**Project:** PresenceForge
**Package:** `phaindcrd.presenceforge`
**Repository:** https://github.com/Phaindcrd/PresenceForge

This notice describes the app's intended data flows based on the available source code. Third-party services and SDKs may have their own data practices.

## 1. Data stored on your device

PresenceForge uses local storage for preferences and app data. Its implementation includes a Room database (`presenceforge.db`) and a DataStore preferences file (`presenceforge_prefs`).

Depending on the features used, local data may include saved Rich Presence presets, automation rules, image references, quest-tracking data, and display preferences.

The Android manifest sets `allowBackup=false`. This setting does not guarantee protection against every form of device-level access or data exposure.

## 2. Discord Rich Presence

When you publish an activity, PresenceForge sends configured activity fields to Discord through its Discord Social SDK integration. Depending on your settings, these may include details, state, timestamps, asset references, party information, and button labels or URLs.

Discord processes information it receives under its own terms and privacy practices. PresenceForge cannot control how Discord handles information after transmission.

The documented workflow does not ask you to enter your Discord password or user token into PresenceForge. This is not a guarantee about every third-party component or a substitute for a security audit.

## 3. Network requests and external services

Depending on the features you use, PresenceForge may connect to:

- **GitHub Releases API:** Checks `https://api.github.com/repos/Phaindcrd/PresenceForge/releases/latest` for the latest published release (bounded response size; allows up to 2 redirects strictly within `https://api.github.com` on the default HTTPS port without URL credentials). The request includes an app-version `User-Agent`.
- **Discord application assets API and CDN:** Retrieves application asset metadata from `https://discord.com/api/v10/oauth2/applications/{appId}/assets` (redirects disabled, bounded response size) and loads asset previews over HTTPS from `https://cdn.discordapp.com/app-assets/...` when those features are used.
- **Built-in template artwork (`tpl_*` on GitHub Pages):** In-app previews render bundled Android drawable resources locally without network requests. When you publish an activity using a built-in template key to Discord, PresenceForge resolves that key to a public HTTPS PNG URL hosted on GitHub Pages (`https://phaindcrd.github.io/PresenceForge-assets/assets/<key>.png`) so Discord's clients and media proxy can fetch and display the image. Those external requests are governed by GitHub's and Discord's privacy policies.
- **User-provided image URLs (validation and in-app preview):**
  - *URL validation:* Sends an HTTPS `HEAD` request with redirects disabled (`instanceFollowRedirects = false`), bypassing local proxies (`Proxy.NO_PROXY`), rejecting non-public IPv4/IPv6 addresses, URL credentials, and non-443 ports, and verifying the connected peer IP before the TLS handshake.
  - *In-app remote image previews (Coil):* Loads HTTPS images on standard port 443 without URL credentials, bypassing local proxies (`Proxy.NO_PROXY`), enforcing IANA IPv4/IPv6 public-address checks during DNS lookup, TCP socket connect, and pre-TLS socket wrapping, blocking HTTPS-to-HTTP downgrade redirects, re-validating every HTTPS redirect target, and capping image responses at 10 MB (both declared `Content-Length` and streamed body). Local `file://` rendering is restricted to app-private `library_images` and `local_covers` directories; external `content://` and unowned `file://` URIs are blocked.
- **External image-search websites:** Image-search actions may open third-party search pages in your browser.
- **YouTube:** The optional Easter egg can open a YouTube link in an external app or browser. Any subsequent network activity is handled by that app or browser.

These services may receive technical information such as your IP address, request headers, requested URL, and request time. Their own privacy policies and terms apply.

PresenceForge does not need to send every type of data listed above during every session. Network activity depends on which features you use.

## 4. Optional media access

If you enable the relevant Android notification access and use media-monitoring features, PresenceForge can read metadata exposed by active media sessions. Depending on the media app and available metadata, this may include a track title, artist, album, artwork reference, duration, and playback position.

If you enable a Now Playing or automation workflow that publishes this information, selected media metadata may be sent to Discord as part of your Rich Presence activity.

Only grant notification access if you understand and want this functionality. You can manage this access in Android Settings.

## 5. Usage Access and device context

If you enable Android Usage Access for PresenceForge, the app can query usage statistics to identify a recently used app. Without this access, the foreground-app value used by the app's automation context is unavailable.

Automation features can also check the battery percentage, charging state, connected audio-output devices, and active media-session metadata. Depending on your configuration, template variables such as `{battery}`, `{charging}`, `{app}`, `{track}`, and `{artist}` can insert these values into Rich Presence fields.

If an activity containing these values is published, the selected information is sent to Discord and may be visible to others according to Discord's activity and privacy settings. The exact information included depends on your presets, templates, automation rules, and Discord settings.

Usage Access is a special Android access setting, separate from notification access. Enable it only if you want the related automation functionality. You can review or revoke it in Android Settings.

## 6. Analytics and app-owned servers

This notice does not establish that every bundled third-party component is free of telemetry. Review the app's dependencies and the relevant third-party documentation if you need to assess telemetry in a particular build.

This notice does not identify an app-owned backend as part of the documented features. The external service connections described above may still process network requests and associated technical information.

## 7. Data retention and deletion

App data stored locally generally remains on the device until you remove it through the app, clear its storage, or uninstall it. Exact behavior depends on Android and the data involved.

Data already sent to Discord or another external service is subject to that service's retention and deletion policies. Removing local data does not automatically delete information held by those services.

## 8. Contact and changes

For privacy questions or concerns, contact the maintainer through the project's GitHub repository. Do not post passwords, tokens, private account information, or other sensitive data in public issues.

This notice may be updated as the app's features and data flows change. Check this file for the latest published version.
