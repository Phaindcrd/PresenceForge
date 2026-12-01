# PresenceForge (v1.0)

- **Author:** Phaindcrd
- **Package ID:** `phaindcrd.presenceforge`
- **Repository:** https://github.com/Phaindcrd/PresenceForge

Android Rich Presence Studio powered by the official **Discord Social SDK (>= 1.10)** unauthenticated Android RPC transport.

## Key Features
- **Dedicated Show Rich Presence Toggle:** Turn Discord Rich Presence on/off directly from Studio with real SDK status synchronization (Idle, Publishing, Live, Off, Error).
- **Zero OAuth / Zero User Tokens:** Publishes directly to the signed-in Discord Android app via your Discord Application ID (`SetApplicationId` + `UpdateRichPresence` / `ClearRichPresence`).
- **Complete Studio & Live Preview:** Full SDK field support (Details/State + URLs, Assets + Invite Cover Image, Party Size + Privacy, Timestamps, Buttons, Streaming workflow, Hang/Custom workflow), official validation, Impersonation Guard, and live ticking previews.
- **Account Compatibility Diagnostics:** Clear distinction between SDK/RPC errors, missing Discord app, invalid Application ID, and Discord account Activity Privacy / Invisible status settings.
- **Library, Automations & Offline Quest Companion:** 22 templates, Style Helper, JSON/QR sharing, Image Validator + 1:1 1024x1024 cropper, Foreground Service keepalive, Quick Settings tile, Glance widget, rules, Now Playing, and manual offline Quest tracker.
- **Dark & Grey Aesthetic + 60-144 Hz:** Curated dark-grey accent themes and hardware-accelerated spring animations.

## Build & Export APK
1. Download `DiscordSocialSdk-*.zip` (>= 1.10) from the [Discord Developer Portal](https://discord.com/developers/applications) -> your Team-owned App -> **Discord Social SDK -> Downloads**, and extract `lib/release/discord_partner_sdk.aar`.
2. Copy it to `engine/libs/discord_partner_sdk.aar`.
3. Open this project in Android Studio (install **NDK** and **CMake 3.22.1** via SDK Manager).
4. Run tests and build the debug APK:
   ```bash
   ./gradlew clean testDebugUnitTest lintDebug assembleDebug
   ```
   Output: `app/build/outputs/apk/debug/app-debug.apk`.
