# Support and Troubleshooting

## Choosing the right channel

- **Configuration & Rich Presence visibility issues:** Follow the troubleshooting checklist below first.
- **Bug reports:** Open a [Bug Report](https://github.com/Phaindcrd/PresenceForge/issues/new?template=bug_report.yml) on GitHub after checking existing issues.
- **Feature requests:** Open a [Feature Request](https://github.com/Phaindcrd/PresenceForge/issues/new?template=feature_request.yml) on GitHub.
- **Security vulnerabilities:** Do **not** open a public issue; follow [SECURITY.md](SECURITY.md) for private reporting.

## Discord Rich Presence troubleshooting

If an activity does not appear as expected:

1. Confirm that the official **Discord** Android app (`com.discord`) is installed and signed in.
2. Check **Discord Settings → Activity Privacy** and verify that your Discord status is not set to **Invisible**.
3. Verify that your numeric **Discord Application ID** in PresenceForge **Settings** is correct.
4. Open **Settings → Diagnostics** in PresenceForge to check Discord app detection, SDK binding, Android permissions, artwork validation, and recent redacted logs.
5. If using Media / Now Playing or Foreground App automation rules, confirm that **Notification Access** or **Usage Access** is enabled in Android Settings.
6. If using custom artwork, note that locally cropped images (`local_covers` / `library_images`) preview only on-device; other Discord users require a public HTTPS image URL or an uploaded Discord Developer Portal asset key.

Discord applies its own privacy settings, activity-type rules, and client display limits. PresenceForge cannot guarantee that every published activity will be visible to every viewer.

## What to include in a bug report

- Tap **Settings → About → Copy info** inside PresenceForge to copy non-sensitive build metadata (version, package ID, SDK bundled state, Android API level) without exposing tokens or Application IDs.
- Your device model and how the APK was built or installed.
- Minimal steps to reproduce, plus expected vs. actual behavior.
- Sanitized diagnostics output or screenshots with any private information removed.

**Never post** passwords, Discord user tokens, access tokens, signing keys, or sensitive personal information.

## Response expectations

Issues are reviewed on a best-effort basis by the repository maintainer. Response times and fixes are not guaranteed.
