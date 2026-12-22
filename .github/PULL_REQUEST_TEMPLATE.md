## Summary

<!-- Briefly describe what this pull request changes and why. -->

## Related Issue

<!-- Link any related issue, e.g. Fixes #123, or write N/A. -->

## Validation & Test Results

- [ ] `gradle testDebugUnitTest lintDebug assembleDebug --no-daemon` (or verified via PresenceForge CI)
- [ ] `gradle testReleaseUnitTest lintRelease licenseeAndroidRelease assembleRelease --no-daemon` (or verified via PresenceForge CI)
- [ ] Physical device / emulator verification (if UI, lifecycle, or native behavior changed — note explicitly if not run)

## Checklist

- [ ] No proprietary Discord Social SDK binaries (`engine/libs/discord_partner_sdk.aar`), secrets, tokens, or signing keystores are included.
- [ ] User-visible string changes are localized across all 13 supported locales (`values` + 12 `values-*` directories) where applicable.
- [ ] Any new permissions, network requests, or external URLs are documented in `PRIVACY.md` and `README.md`.
- [ ] Existing tests pass and regression tests were added for bug fixes or new behavior.
