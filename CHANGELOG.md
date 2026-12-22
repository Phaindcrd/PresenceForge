# Changelog

Notable changes to PresenceForge are documented here.

## Unreleased

### Added & Improved
- **Studio, Live Preview & Active RP Status:** Isolated draft editing vs. saved presets, real-time local Live Preview, deterministic active-state tracking (`Selected` / `Published` / `Automation Rule`), and verified Discord account handle display when exposed by the SDK.
- **Preset Manager, Auto Rules & SAF Backup v2:** Full CRUD preset workflows, deterministic priority + lower-ID tie-breaking automation rules with manual override pause/resume, and transactional Storage Access Framework v2 JSON backup/restore (`MERGE` / `REPLACE` with strict ID remapping and stale preference cleanup).
- **Diagnostics & Network/Image Hardening:** On-demand Diagnostics Dashboard with 200-entry redacted logs; end-to-end HTTPS image validation (`ImageUrlValidator` + Coil `SafeImageHttpClient`) with IANA IPv4/IPv6 public-address enforcement across DNS/TCP/TLS, HTTPS-to-HTTP downgrade blocking, 10 MB streaming cap, and app-private local image URI isolation.
- **Material 3 UI, Motion & 13 Locales:** Unified Material 3 button/badge primitives, `LocalReducedMotion` compliance, 20 curated color themes, redesigned in-app About section, and full localization parity across 13 locales.
- **Documentation & CI:** Redesigned root `README.md`, GitHub Issue/PR templates, and CI validation covering debug/release unit tests, debug/release Android Lint, Cash App Licensee, `assembleDebug`, and R8 `assembleRelease`.

### Pending before v1.0.0
- Physical Android device & OEM runtime verification and real-device screenshots.
- Production release signing configuration and first official GitHub Release.

## 1.0.0

Not published yet. Official release notes and date will be added when `v1.0.0` is signed and approved for release.
