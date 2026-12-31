<div align="center">
  <sub><a href="README.md">README</a> &nbsp;&middot;&nbsp; <a href="SECURITY.md">Security</a> &nbsp;&middot;&nbsp; <a href="PRIVACY.md">Privacy</a> &nbsp;&middot;&nbsp; <a href="CONTRIBUTING.md">Contributing</a> &nbsp;&middot;&nbsp; <a href="SUPPORT.md">Support</a> &nbsp;&middot;&nbsp; <strong>Changelog</strong> &nbsp;&middot;&nbsp; <a href="CODE_OF_CONDUCT.md">Code of Conduct</a> &nbsp;&middot;&nbsp; <a href="THIRD_PARTY_LICENSES.md">Licenses</a></sub>
</div>

# Changelog

All notable changes to **PresenceForge** are documented in this file.

---

## `v1.1.0-alpha1` (Pre-release · 2026-12-31)

### Presence Composer, Preset Hub, Scheduler & Inspector
- **Presence Composer Upgrades:** Added coalesced undo/redo history, searchable/filterable artwork catalog (`All` / `GIF` / `Static`), artwork origin badges, and retryable preview rendering in Studio.
- **Preset Hub & 30 Zero-Reuse Templates:** Streamlined built-in templates to 30 curated zero-reuse presets (60 distinct artworks across 15 categories, preserving all 217 hosted public assets), added preset sorting, single-preset SAF `.json` export/import, clearable search, and a non-destructive Import Preview dialog surfacing validation errors, conflicts, and local-only artwork warnings before saving.
- **Weekly Presence Scheduler & Execution History:** Redesigned Schedule cards into uncluttered 2-row layouts with `PresenceSlider` rotation control, weekly day-of-week schedule specs, one-tap Day Presets (`Every day` / `Weekdays` / `Weekends`) & Quick Time Windows, cross-midnight rollover, DST-safe next-transition labels refreshed on resume, overlap indicators, WorkManager (`PresenceScheduleWorker`) boundary wakeups, boot/timezone rescheduling, and a persistent 30-entry Execution History timeline.
- **Presence Inspector & Diagnostics Fixes:** Added live publish-lifecycle status distinguishing local SDK acknowledgement from Discord client display, header OK/Warn/Error summary pill, actionable troubleshooting hints, and a filterable 200-entry redacted event log; fixed hidden `DIAG_BATTERY` checks and public-artwork status classification.

### Advanced Quest Companion, 100% 13-Locale UI & Reliability Fixes
- **Redesigned 4-Section Quest Workspace & 5-Tab Navigation:** Restored reachable 5-tab navigation (`Studio`, `Library`, `Schedule`, `Quests`, `Settings`) and built an animated 4-tab Quest Companion (`Quests`, `Plan`, `Health`, `Orbs`) strictly decoupled from Rich Presence publishing: 4-metric Hero Dashboard + Next Recommended spotlight, status/platform filters, animated progress cards with `+5m` quick log, Quest Requirement Analyzer, Workflow Engine, honest local Activity Verification Monitor, Multi-Quest Scheduler, `CONFIRMED` / `POSSIBLE` / `UNKNOWN` Failure Analyzer, Orbs balance hero + quick presets, CSV formula-injection neutralization (CWE-1236), and bounded JSON import/export.
- **100% End-to-End 13-Language Localization:** Eliminated hardcoded English enum labels, ViewModel snackbars, diagnostic titles, and Quest issue messages via `UiLabelLocalizer` and +162 new localized keys across all 13 languages (`752` keys total, enforced by `LocalizationConsistencyTest`).
- **Bug Fixes & Lossless Storage Upgrades:** Fixed missing-app non-local return in `QuestsViewModel.launchTargetApp`, prevented duplicate Orbs ledger credits on status cycling, cleared finished workflows cleanly, hardened `QuestTimerService` to preserve `DONE`/`CLAIMED` states and require manual Discord confirmation, added lossless Room `MIGRATION_4_5` (`fallbackToDestructiveMigrationFrom(1, 2, 3)` for pre-v1.0 builds), and extended `FullBackupManager` to preserve all portable v5 Quest fields cleanly.

---

## `v1.0.0` (2026-12-28)

### Studio, Library & Artwork
- **30 Curated Templates & 217 Hosted Assets:** Streamlined 15-category template library (30 standout presets, 60 distinct large/small artworks with zero reuse across templates) backed by the full 217 validated public asset library (132 authentic static PNGs and 85 animated GIFs, zero synthetic placeholder icons) on `Phaindcrd/PresenceForge-assets` for Studio customization, with 1:1 in-app preview and Discord Media Proxy URL parity.
- **Zero-Bleed Discord Artwork Compositing:** `DiscordArtworkComposite` and `DiscordArtworkSpec` (`CARD`, `STUDIO_POPOUT`, `PREVIEW_DIALOG`) with crisp high-quality scaling and clean small-picture overlays.
- **14 Unicode Font Styles & 3-Tier Decorations:** `UnicodeFontStyle` suite with lossless plain-text reset, 12 Aura presets, quick case/spacing transforms (`UPPER`, `lower`, `Title`, `S p a c e d`), 20 aesthetic frames, 14 dividers, 133 categorized symbols & kaomoji, and distinct `Clean` / `Styled` / `Maximalist` template decoration tiers with live in-preview style overrides.
- **Streamlined Studio & Accurate Live Preview:** 4 summary-badged collapsible editor cards, interactive 3-step OAuth2 PKCE Connect Discord guide, verified account tracking, normalized session-timestamp comparison for stable `LIVE` / `EDITED` / `SYNCING` / `PAUSED` / `ERROR` / `PREVIEW` badges, and a live HUD dot on the navigation bar.

### Performance, UI & Polish
- **Reliable GIF Loading & Low-Latency Discord Sync:** Upgraded Coil disk cache to 160 MB with static first-frame rendering in Library cards/pickers and instant animated playback in Template Preview & Studio Live Preview, validated public DNS caching, HTTP/2 connection pooling, and scroll-ahead prefetching; added an adaptive JNI callback pump (`0ms` wake-up, `6ms` active / `32ms` idle) and active gateway session reuse for instant Rich Presence updates.
- **Nunito Default Typography & Custom Controls:** Bundled official Google Fonts **Nunito** (10 built-in font families total), replaced default dotted Material 3 sliders with `PresenceSlider` (centered radial press glow and tactile drag lift), and refined press-frame alignment across Settings & About.
- **Live Update Status Indicators:** Added an automatic silent startup release check powering a color-coded `v1.0` status badge in **Check for Updates** (green when up to date, amber when outdated) and a matching amber indicator dot on the Settings navigation gear icon.
- **Starting Screen, Easter Eggs & 13-Locale Parity:** Light/dark native splash + `PresenceStartingScreen` cold-start reveal, louder layered 44.1 kHz synth SFX on About, 3-2-1 countdown on the Health Check **Diagnostics Overdrive** Easter egg, standardized short hyphens across UI/docs, and 100% 13-locale parity enforced via `LocalizationConsistencyTest`.

### Reliability, Security & Release Pipeline
- **Android 12-15 Service & Media Hardening:** Guarded `startForeground` and notification updates in `PresenceKeeperService` and `QuestTimerService` against OS/OEM foreground-service restrictions, eliminated the `ACTION_FOREGROUND_SYNC` double-publish race, hardened `NowPlayingInfo.artUri` validation via `DiscordAssetSanitizer.isSafeExternalHttpsUrl`, and added `data_extraction_rules.xml` + `backup_rules.xml` to exclude private data and encrypted token prefs from cloud backup and device-to-device transfers.
- **Automation, SAF Backup v2 & Diagnostics:** Deterministic priority-based Auto Presence rules, transactional SAF v2 JSON backup/restore (`MERGE` / `REPLACE` with strict ID remapping), and streamlined Diagnostics health checks with 200-entry redacted logs.
- **End-to-End Network & Image Hardening:** Enforced HTTPS port 443, `Proxy.NO_PROXY`, IANA IPv4/IPv6 public-address filtering across DNS/TCP/TLS, HTTPS-to-HTTP redirect downgrade blocking, 10 MB streaming cap, and app-private local image URI isolation.
- **Signed Release Pipeline:** Full Gradle debug/release unit tests, debug/release Android Lint, Cash App Licensee audit, `assembleDebug`, R8 `assembleRelease`, production Android Keystore signing in `.github/workflows/release.yml`, `apksigner` verification, and `SHA256SUMS.txt`.
