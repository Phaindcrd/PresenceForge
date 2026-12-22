# Contributing to PresenceForge

Thank you for your interest in contributing. Bug reports, focused fixes, documentation improvements, localization updates, accessibility work, and well-tested feature proposals are welcome.

## Before you start

- Check existing [issues](https://github.com/Phaindcrd/PresenceForge/issues) and pull requests to avoid duplicating work.
- For substantial changes, open an issue first to discuss the proposed approach.
- Be respectful and follow the project's [Code of Conduct](CODE_OF_CONDUCT.md).
- For suspected security vulnerabilities, follow [SECURITY.md](SECURITY.md) instead of opening a public issue or PR.

## Development environment

PresenceForge currently builds with:

- **JDK:** 17
- **Gradle:** 8.10.2 · **Android Gradle Plugin:** 8.7.3 · **Kotlin:** 2.1.0
- **Android SDK:** Platform 35 · Build Tools 35.0.0 (`minSdk 24`, `targetSdk 35`)
- **Android NDK:** 27.0.12077973 · **CMake:** 3.22.1

## Proprietary Discord Social SDK prerequisite

- PresenceForge links against `DiscordSocialSdk-1.11.24259` (`discord_partner_sdk.aar`).
- Obtain the AAR through an authorized [Discord Developer Portal](https://discord.com/developers/applications) account and place it locally at `engine/libs/discord_partner_sdk.aar` (gitignored).
- **Never commit** `discord_partner_sdk.aar` to the public repository or redistribute it unless Discord's SDK terms explicitly permit doing so.

## Build and verification

With the authorized SDK AAR in place, run the same checks executed by PresenceForge CI:

```bash
# Debug unit tests, Android Lint, and Debug APK
gradle testDebugUnitTest lintDebug assembleDebug --no-daemon

# Release unit tests, Release Lint, Licensee dependency audit, and R8 release assembly check
gradle testReleaseUnitTest lintRelease licenseeAndroidRelease assembleRelease --no-daemon
```

> **Note:** CI validates R8 minification (`assembleRelease` using the debug signing configuration) and publishes a debug APK artifact; production release signing is not configured in the repository.

## Localization & UI conventions

- Keep all user-visible strings in Android XML resources and maintain key/placeholder parity across all 13 supported locales (`app/src/main/res/values` + 12 `values-*` directories).
- Respect `LocalReducedMotion` for Compose animations and maintain accessible touch targets (`>= 48.dp`) and content descriptions.

## Pull request checklist

- Explain the problem, scope, and behavior change clearly.
- Add or update unit tests when fixing bugs or changing logic.
- Update [PRIVACY.md](PRIVACY.md) and [README.md](README.md) if adding permissions, network requests, or external endpoints.
- Never commit credentials, tokens, private user data, SDK binaries, or signing keystores.
- Include exact test results (and note clearly if physical-device verification was not performed).
