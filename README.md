# PresenceForge

- **Author:** Phaindcrd
- **Package ID:** `phaindcrd.presenceforge`
- **Repository:** https://github.com/Phaindcrd/PresenceForge

Android app for configuring Discord Rich Presence through the Discord Social SDK 1.11.24259.

## Key Features
- **Dedicated Show Rich Presence Toggle:** Turn Discord Rich Presence on/off directly from Studio with status indicators for Idle, Publishing, Live, Off, and Error.
- **No Discord password or user token requested by the documented workflow:** Publishes directly to the signed-in Discord Android app via your Discord Application ID (`SetApplicationId` + `UpdateRichPresence` / `ClearRichPresence`).
- **Studio & Live Preview:** Configure Rich Presence fields such as Details/State, URLs, assets and invite cover images, party settings, timestamps, and buttons. Streaming, Hang, and Custom Status modes have SDK/Discord limitations; validation includes an impersonation-related keyword filter and live ticking previews.
- **Discord Activity Troubleshooting Guide:** Guidance for checking Discord Activity Privacy, Invisible status, sign-in, and activity visibility.
- **Library, Automations & Offline Quest Companion:** built-in templates, Style Helper, JSON/QR sharing, Image Validator + 1:1 1024x1024 cropper, Foreground Service keepalive, Quick Settings tile, Glance widget, rules, Now Playing, and manual offline Quest tracker.
- **Dark & Grey Aesthetic:** Curated dark-grey accent themes, spring animations, and a refresh-rate preference that selects from display modes supported by the device (with selectable targets up to 165 Hz where available).

## Build a Debug APK
1. Download `DiscordSocialSdk-1.11.24259.zip` from the [Discord Developer Portal](https://discord.com/developers/applications) -> your Team-owned App -> **Discord Social SDK -> Downloads**, and extract `lib/release/discord_partner_sdk.aar`.
2. Copy it to `engine/libs/discord_partner_sdk.aar`.
3. Open this project in Android Studio (install **NDK** and **CMake 3.22.1** via SDK Manager).
4. Run tests and build the debug APK:
   ```bash
   gradle testDebugUnitTest lintDebug assembleDebug --no-daemon
   ```
   Output: `app/build/outputs/apk/debug/app-debug.apk`.

## Project status

Documentation is being prepared for the intended v1.0 release. Check GitHub Releases for an official published build:
https://github.com/Phaindcrd/PresenceForge/releases

The current CI workflow builds a debug APK, not a production-signed release APK.


## Documentation

- [Privacy notice](PRIVACY.md)
- [Security policy](SECURITY.md)
- [Contributing guide](CONTRIBUTING.md)
- [Code of conduct](CODE_OF_CONDUCT.md)
- [Changelog](CHANGELOG.md)
- [Third-party licenses](THIRD_PARTY_LICENSES.md)
- [Support and troubleshooting](SUPPORT.md)
- [MIT License](LICENSE)

## Disclaimer

PresenceForge is an independent community project and is not endorsed by or affiliated with Discord unless explicitly stated otherwise. Third-party components remain subject to their own terms.
