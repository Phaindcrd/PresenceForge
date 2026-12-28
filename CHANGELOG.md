<div align="center">
  <sub><a href="README.md">README</a> &nbsp;&middot;&nbsp; <a href="SECURITY.md">Security</a> &nbsp;&middot;&nbsp; <a href="PRIVACY.md">Privacy</a> &nbsp;&middot;&nbsp; <a href="CONTRIBUTING.md">Contributing</a> &nbsp;&middot;&nbsp; <strong>Changelog</strong> &nbsp;&middot;&nbsp; <a href="THIRD_PARTY_LICENSES.md">Licenses</a></sub>
</div>

# Changelog

All notable changes to **PresenceForge** are documented in this file.

---

## Unreleased (`v1.0`)

### Studio, Library & Artwork
- **150+ Aesthetic Presets & 207 Hosted Assets:** Curated 12-category preset library backed by 207 validated public assets (122 static PNGs and 85 animated anime GIFs) on `Phaindcrd/PresenceForge-assets` with 1:1 in-app preview and Discord Media Proxy URL parity.
- **Zero-Bleed Discord Artwork Compositing:** Redesigned `DiscordArtworkComposite` and `DiscordArtworkSpec` (`CARD`, `STUDIO_POPOUT`, `PREVIEW_DIALOG`) with crisp high-quality scaling and clean small-picture overlays.
- **Comprehensive Text Style & Symbols:** Expanded `UnicodeFontStyle` to 14 tofu-free styles with lossless plain-text reset, quick case/spacing transforms (`UPPER`, `lower`, `Title`, `S p a c e d`), 20 aesthetic frames, 14 dividers, and 115+ categorized symbols & kaomoji.
- **Decluttered Studio & Live Preview:** Consolidated Studio into 4 summary-badged collapsible cards with quick presets (timers, buttons, party), live target preview, verified Discord OAuth2 PKCE + IPC account tracking, and a live HUD indicator on the navigation bar.

### UI, Motion & Polish
- **Custom `PresenceSlider` & Press Glow:** Replaced default dotted Material 3 sliders in Settings with a clean pill-track slider featuring centered radial press glow, tactile drag lift, scroll-safe gesture handling, and 1-tap scale/corner preset chips.
- **Redesigned Starting Screen:** Added light/dark native splash theme attributes (`values-v31` / `values-night-v31`) and a GPU-accelerated, tap-to-skip, reduced-motion-compliant `PresenceStartingScreen` cold-start reveal.
- **Easter Eggs & Audio:** Upgraded the About Easter egg SFX to a louder, richer 44.1 kHz layered synth fanfare with `tanh` soft-limiting, and added the **Diagnostics Overdrive** anime GIF Easter egg to **Run Checks**.
- **Motion & 13-Locale Parity:** Adopted Material 3 Emphasized easing across navigation and collapsible panels, verified consistent `v1.0` display across UI and docs, and enforced full 13-locale parity via `LocalizationConsistencyTest`.

### Reliability, Security & CI
- **Automation, SAF Backup v2 & Diagnostics:** Deterministic priority-based Auto Presence rules, transactional SAF v2 JSON backup/restore (`MERGE` / `REPLACE` with strict ID remapping), and streamlined Diagnostics health checks with 200-entry redacted logs.
- **End-to-End Network & Image Hardening:** Enforced HTTPS port 443, `Proxy.NO_PROXY`, IANA IPv4/IPv6 public-address filtering across DNS/TCP/TLS, HTTPS-to-HTTP redirect downgrade blocking, 10 MB streaming cap, and app-private local image URI isolation.
- **CI Verification:** Full Gradle debug/release unit tests, debug/release Android Lint, Cash App Licensee audit, `assembleDebug`, and R8 `assembleRelease`.

### Remaining Before First Signed `v1.0` Release
- Physical Android device & OEM runtime verification pass and real-device screenshots.
- Production release signing configuration and first signed `v1.0` GitHub Release.

---

## `v1.0`

*Not yet tagged on GitHub Releases. Official release date and checksums will be published once the signed build is finalized.*
