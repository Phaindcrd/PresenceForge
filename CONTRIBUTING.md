<div align="center">
  <sub><a href="README.md">README</a> &nbsp;&middot;&nbsp; <a href="SECURITY.md">Security</a> &nbsp;&middot;&nbsp; <a href="PRIVACY.md">Privacy</a> &nbsp;&middot;&nbsp; <strong>Contributing</strong> &nbsp;&middot;&nbsp; <a href="SUPPORT.md">Support</a> &nbsp;&middot;&nbsp; <a href="CHANGELOG.md">Changelog</a> &nbsp;&middot;&nbsp; <a href="CODE_OF_CONDUCT.md">Code of Conduct</a> &nbsp;&middot;&nbsp; <a href="THIRD_PARTY_LICENSES.md">Licenses</a></sub>
</div>

# Contributing to PresenceForge

Bug reports, focused fixes, documentation improvements, localization updates, accessibility enhancements, and well-tested feature proposals are welcome.

---

## Before You Start

- Search existing [Issues](https://github.com/Phaindcrd/PresenceForge/issues) and [Pull Requests](https://github.com/Phaindcrd/PresenceForge/pulls) to avoid duplicate effort.
- Open an issue first before starting large architectural changes.
- Follow the [Code of Conduct](CODE_OF_CONDUCT.md) in all interactions.
- Report suspected security issues privately via [SECURITY.md](SECURITY.md) - never in a public issue or PR.

---

## Development Environment

| Tool / SDK | Required Version |
| :--- | :--- |
| **JDK** | `17` |
| **Gradle** | `8.10.2` |
| **Android Gradle Plugin** | `8.7.3` |
| **Kotlin** | `2.1.0` |
| **Android SDK** | Platform `35` · Build Tools `35.0.0` (`minSdk 24`, `targetSdk 35`) |
| **Android NDK / CMake** | `27.0.12077973` / `3.22.1` |

### Proprietary Discord Social SDK Prerequisite

> [!IMPORTANT]
> PresenceForge links against `DiscordSocialSdk-1.11.24259` (`discord_partner_sdk.aar`). Obtain it through an authorized [Discord Developer Portal](https://discord.com/developers/applications) account and place it locally at `engine/libs/discord_partner_sdk.aar` (gitignored). **Never commit** SDK binaries to the repository.

---

## Build & Verification

Run the exact CI-equivalent verification commands before opening a pull request:

```bash
# Debug unit tests, Android Lint, and Debug APK
gradle testDebugUnitTest lintDebug assembleDebug --no-daemon

# Release unit tests, Release Lint, Licensee dependency audit, and R8 release assembly
gradle testReleaseUnitTest lintRelease licenseeAndroidRelease assembleRelease --no-daemon
```

> [!NOTE]
> Pull-request CI (`build-apk.yml`) validates R8 minification (`assembleRelease` using the debug signing config) and publishes debug APK artifacts. Official production release APKs are signed exclusively in `.github/workflows/release.yml` using scoped GitHub Actions secrets - production keystores are never stored in the repository.

---

## Engineering & UI Standards

- **Localization:** Keep all user-visible strings in Android XML resources with 100% key and placeholder parity across all **13 supported locales** (`app/src/main/res/values` + 12 `values-*` directories). `LocalizationConsistencyTest` enforces this automatically.
- **Motion & Accessibility:** Respect `LocalReducedMotion` for Compose animations, keep touch targets `>= 48.dp`, and provide meaningful content descriptions.
- **Privacy & Security:** Any new permission, network endpoint, or external host must be documented accurately in [PRIVACY.md](PRIVACY.md) and [README.md](README.md) and routed through hardened HTTPS clients where applicable.

---

## Pull Request Checklist

- [ ] Clearly explain the problem, scope, and behavioral impact.
- [ ] Add or update unit tests for bug fixes and new domain logic.
- [ ] Pass all debug/release unit tests, lint checks, and Licensee license checks.
- [ ] Maintain 13-locale string parity with zero unused or broken keys.
- [ ] Confirm zero secrets, tokens, keystores, or proprietary SDK binaries are staged.
- [ ] State clearly whether physical-device verification was performed.
