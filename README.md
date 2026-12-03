# PresenceForge

PresenceForge is an Android application for creating and managing custom Discord Rich Presence activities.

- **Application ID:** `phaindcrd.presenceforge`
- **Current version:** 1.0
- **Repository:** https://github.com/Phaindcrd/PresenceForge

## Features

- Rich Presence studio with a live preview
- Presets and reusable activity templates
- Custom themes, fonts, and localized interface
- Activity scheduling and automation tools
- Image and asset utilities
- Backup and preset-sharing features
- Widgets and quick-access controls

Feature availability depends on the connected Discord app, SDK compatibility, Android version, and account settings.

## Requirements

- Android 7.0 (API 24) or later
- A compatible Discord Android app and Discord application configuration
- Discord Social SDK obtained through an authorized Discord Developer Portal account for a full SDK-enabled build
- Java 17 and Android build tools for local development

## Build from source

The Discord Social SDK is not included in this public repository.

1. Obtain the Discord Social SDK through the official [Discord Developer Portal](https://discord.com/developers/applications) and comply with its applicable terms.
2. Place the authorized `discord_partner_sdk.aar` file at:

   `engine/libs/discord_partner_sdk.aar`

3. Install the Android SDK, NDK, and CMake version required by the project.
4. From the repository root, run the Gradle tasks using a compatible Gradle installation:

   ```bash
   gradle testDebugUnitTest lintDebug assembleDebug --no-daemon
   ```

5. Find the debug APK under:

   `app/build/outputs/apk/debug/`

The public CI workflow tests the source without the Discord SDK. It does not produce the full SDK-enabled release APK.

## Releases

Download published APKs from the repository's GitHub Releases page. Verify that an APK comes from the official PresenceForge repository before installing it.

Android may display an installation warning for APKs distributed outside Google Play. Do not disable device security protections simply to install an application.

## Privacy and security

- Do not commit signing keys, credentials, local configuration, or the Discord Social SDK AAR.
- Keep release signing credentials private and maintain a secure backup of the release keystore.
- Review requested Android permissions and configure Discord activity privacy settings according to your preferences.

## Third-party software

PresenceForge integrates with Discord Social SDK when the SDK is provided by an authorized developer. PresenceForge is an independent project and is not affiliated with or endorsed by Discord.

Discord and its SDK remain subject to their own terms and applicable licenses. Obtain third-party assets and dependencies from their authorized sources.

## Development status

Builds and features should be considered verified only after the relevant tests and device checks pass. See the GitHub Actions workflow for the checks performed on public source code.
