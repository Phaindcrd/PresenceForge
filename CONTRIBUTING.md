# Contributing to PresenceForge

Thank you for your interest in contributing. Bug reports, focused fixes, documentation improvements, accessibility work, and well-tested feature proposals are welcome.

## Before you start

- Check existing issues and pull requests to avoid duplicating work.
- For substantial changes, open an issue first to discuss the proposed approach.
- Be respectful and follow the project's Code of Conduct.

## Development environment

The project currently uses:
- JDK 17
- Gradle 8.10.2
- Android SDK platform and build tools 35
- Android NDK 27.0.12077973
- CMake 3.22.1

## Discord SDK

- Never commit `discord_partner_sdk.aar` to the public repository.
- Obtain the SDK through an authorized Discord Developer Portal account.
- Do not redistribute it unless its terms permit this.

## Build and test

With the authorized SDK AAR in place, run:

`gradle testDebugUnitTest lintDebug assembleDebug --no-daemon`

The current CI workflow builds a debug APK, not a production-signed release APK.

## Pull request checklist

- Explain the problem and your changes.
- Add or update tests when behavior changes.
- Document new permissions, network requests, and user-visible behavior.
- Consider privacy, security, accessibility, and localization.
- Never include credentials, private user data, SDK binaries, or signing keys.
- Include test results and screenshots for UI changes when relevant.
