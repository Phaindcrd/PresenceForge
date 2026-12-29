<div align="center">
  <sub><a href="README.md">README</a> &nbsp;&middot;&nbsp; <a href="SECURITY.md">Security</a> &nbsp;&middot;&nbsp; <a href="PRIVACY.md">Privacy</a> &nbsp;&middot;&nbsp; <a href="CONTRIBUTING.md">Contributing</a> &nbsp;&middot;&nbsp; <a href="SUPPORT.md">Support</a> &nbsp;&middot;&nbsp; <strong>Changelog</strong> &nbsp;&middot;&nbsp; <a href="CODE_OF_CONDUCT.md">Code of Conduct</a> &nbsp;&middot;&nbsp; <a href="THIRD_PARTY_LICENSES.md">Licenses</a></sub>
</div>

# Changelog

All notable changes to **PresenceForge** are documented in this file.

---

## `v1.0` (2026-12-28)

### Studio, Library & Artwork
- **150 Curated Templates & 207 Hosted Assets:** 12-category template library backed by 207 validated public assets (122 static PNGs and 85 animated anime GIFs) on `Phaindcrd/PresenceForge-assets` with 1:1 in-app preview and Discord Media Proxy URL parity.
- **Zero-Bleed Discord Artwork Compositing:** `DiscordArtworkComposite` and `DiscordArtworkSpec` (`CARD`, `STUDIO_POPOUT`, `PREVIEW_DIALOG`) with crisp high-quality scaling and clean small-picture overlays.
- **30 Unicode Text Styles & 3-Tier Decorations:** Expanded `UnicodeFontStyle` to 30 styles with lossless plain-text reset, quick case/spacing transforms (`UPPER`, `lower`, `Title`, `S p a c e d`), 20 aesthetic frames, 14 dividers, 115+ categorized symbols & kaomoji, and distinct `Clean` / `Styled` / `Maximalist` template decoration tiers with live in-preview style overrides.
- **Streamlined Studio & Accurate Live Preview:** 4 summary-badged collapsible editor cards, interactive 3-step OAuth2 PKCE Connect Discord guide, verified account tracking, normalized session-timestamp comparison for stable `LIVE` / `EDITED` / `SYNCING` / `PAUSED` / `ERROR` / `PREVIEW` badges, and a live HUD dot on the navigation bar.

### Performance, UI & Polish
- **Faster GIF Loading & Low-Latency Discord Sync:** Upgraded Coil disk cache to 96 MB with 60s validated public DNS caching, HTTP/2 connection pooling, and scroll-ahead template GIF prefetching; added an adaptive JNI callback pump (`0ms` wake-up, `6ms` active / `32ms` idle) and active gateway session reuse for instant Rich Presence updates.
- **Nunito Default Typography & Custom Controls:** Bundled official Google Fonts **Nunito** (10 built-in font families total), replaced default dotted Material 3 sliders with `PresenceSlider` (centered radial press glow and tactile drag lift), and refined press-frame alignment across Settings & About.
- **Live Update Status Indicators:** Added an automatic silent startup release check powering a color-coded `v1.0` status badge in **Check for Updates** (green when up to date, amber when outdated) and a matching amber indicator dot on the Settings navigation gear icon.
- **Starting Screen, Easter Eggs & 13-Locale Parity:** Light/dark native splash + `PresenceStartingScreen` cold-start reveal, louder layered 44.1 kHz synth SFX on About, 3-2-1 countdown on the Health Check **Diagnostics Overdrive** Easter egg, standardized short hyphens across UI/docs, and 100% 13-locale parity enforced via `LocalizationConsistencyTest`.

### Reliability, Security & Release Pipeline
- **Android 12-15 Service & Media Hardening:** Guarded `startForeground` and notification updates in `PresenceKeeperService` and `QuestTimerService` against OS/OEM foreground-service restrictions, eliminated the `ACTION_FOREGROUND_SYNC` double-publish race, hardened `NowPlayingInfo.artUri` validation via `DiscordAssetSanitizer.isSafeExternalHttpsUrl`, and added `data_extraction_rules.xml` + `backup_rules.xml` to exclude private data and encrypted token prefs from cloud backup and device-to-device transfers.
- **Automation, SAF Backup v2 & Diagnostics:** Deterministic priority-based Auto Presence rules, transactional SAF v2 JSON backup/restore (`MERGE` / `REPLACE` with strict ID remapping), and streamlined Diagnostics health checks with 200-entry redacted logs.
- **End-to-End Network & Image Hardening:** Enforced HTTPS port 443, `Proxy.NO_PROXY`, IANA IPv4/IPv6 public-address filtering across DNS/TCP/TLS, HTTPS-to-HTTP redirect downgrade blocking, 10 MB streaming cap, and app-private local image URI isolation.
- **Signed Release Pipeline:** Full Gradle debug/release unit tests, debug/release Android Lint, Cash App Licensee audit, `assembleDebug`, R8 `assembleRelease`, production Android Keystore signing in `.github/workflows/release.yml`, `apksigner` verification, and `SHA256SUMS.txt`.
