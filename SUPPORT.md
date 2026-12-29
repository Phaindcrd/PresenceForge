<div align="center">
  <sub><a href="README.md">README</a> &nbsp;&middot;&nbsp; <a href="SECURITY.md">Security</a> &nbsp;&middot;&nbsp; <a href="PRIVACY.md">Privacy</a> &nbsp;&middot;&nbsp; <a href="CONTRIBUTING.md">Contributing</a> &nbsp;&middot;&nbsp; <strong>Support</strong> &nbsp;&middot;&nbsp; <a href="CHANGELOG.md">Changelog</a> &nbsp;&middot;&nbsp; <a href="CODE_OF_CONDUCT.md">Code of Conduct</a> &nbsp;&middot;&nbsp; <a href="THIRD_PARTY_LICENSES.md">Licenses</a></sub>
</div>

# Support & Troubleshooting

## Choosing the Right Channel

| Need | Where to Go |
| :--- | :--- |
| **Rich Presence setup or visibility issue** | Check the troubleshooting table below first |
| **Reproducible bug** | Open a [Bug Report](https://github.com/Phaindcrd/PresenceForge/issues/new?template=bug_report.yml) |
| **Enhancement or feature idea** | Open a [Feature Request](https://github.com/Phaindcrd/PresenceForge/issues/new?template=feature_request.yml) |
| **Security vulnerability** | Follow private disclosure in [SECURITY.md](SECURITY.md) |

---

## Discord Rich Presence Troubleshooting

| Symptom | Recommended Check |
| :--- | :--- |
| **Activity does not appear on Discord** | 1. Verify the official **Discord** Android app (`com.discord`) is installed and signed in.<br/>2. Confirm your Discord status is **not Invisible** and **Activity Privacy** is enabled.<br/>3. Verify your numeric **Discord Application ID** in **Settings** and connect via **OAuth2 (`presenceforge://oauth/callback`)** in **Studio**. |
| **Account name / avatar shows as unlinked** | Tap **Connect Discord** in **Studio** after registering `presenceforge://oauth/callback` under **OAuth2 &rarr; Redirects** in the Discord Developer Portal. |
| **Custom local image is not visible to other users** | Locally cropped images (`local_covers` / `library_images`) preview only on-device for privacy. For public Discord visibility, pick a hosted artwork asset, enter a public HTTPS image URL, or use a Discord Developer Portal asset key. |
| **Automation rule (Media / Foreground App) does not fire** | Open **Settings &rarr; Diagnostics** and confirm **Notification Access** (for Now Playing) or **Usage Access** (for Foreground App) is enabled in Android Settings, and exempt PresenceForge from aggressive battery optimization. |
| **Google Play Protect prompts "Scan app" or "Unrecognized developer"** | Normal for open-source Android APKs distributed directly via GitHub Releases rather than Google Play. Tap **Scan app** (Google verifies the APK in seconds) or **More details &rarr; Install anyway**. PresenceForge is open-source, signed with APK Signature Scheme v2/v3, has zero ads/trackers, and never requests SMS, contacts, location, or Accessibility permissions. |
| **Presence stops after screen-off** | Disable battery optimization for PresenceForge in Android Settings and ensure foreground notifications remain enabled (`POST_NOTIFICATIONS` on Android 13+). |

> [!NOTE]
> Discord enforces its own activity privacy settings, display policies, and client rendering limits. PresenceForge cannot guarantee that every published activity is displayed identically on every Discord client.

---

## Submitting a Useful Bug Report

1. Open **Settings &rarr; About &rarr; Copy info** to copy non-sensitive build metadata (version, package ID, SDK bundled status, Android API level).
2. Open **Settings &rarr; Diagnostics** to run health checks and optionally copy redacted diagnostics logs.
3. Include your device model, Android version, minimal steps to reproduce, and expected vs. actual behavior.

> [!CAUTION]
> **Never post** passwords, Discord user tokens, OAuth access tokens, signing keys, or private account data in public issues.

---

## Response Expectations

Issues are reviewed on a best-effort basis by the repository maintainer; response times and fixes are not guaranteed.
