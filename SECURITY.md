<div align="center">
  <sub><a href="README.md">README</a> &nbsp;&middot;&nbsp; <strong>Security</strong> &nbsp;&middot;&nbsp; <a href="PRIVACY.md">Privacy</a> &nbsp;&middot;&nbsp; <a href="CONTRIBUTING.md">Contributing</a> &nbsp;&middot;&nbsp; <a href="SUPPORT.md">Support</a> &nbsp;&middot;&nbsp; <a href="CHANGELOG.md">Changelog</a> &nbsp;&middot;&nbsp; <a href="CODE_OF_CONDUCT.md">Code of Conduct</a> &nbsp;&middot;&nbsp; <a href="THIRD_PARTY_LICENSES.md">Licenses</a></sub>
</div>

# Security Policy

> [!IMPORTANT]
> Never open a public GitHub issue for a suspected security vulnerability. Coordinate privately with the maintainer so affected users can be protected before details are disclosed.

---

## Supported Versions

Security fixes target the latest published release and the active `main` branch. Official RSA-4096 signed release APKs and `SHA256SUMS.txt` manifests are published exclusively on [GitHub Releases](https://github.com/Phaindcrd/PresenceForge/releases).

| Version / Branch | Security Support | Verification Baseline |
| :--- | :--- | :--- |
| **`v1.0`** (latest release) | Supported | Signed via `release.yml`, `apksigner`-verified, published with `SHA256SUMS.txt` |
| `main` | Supported | Continuously verified by CI (`testDebugUnitTest`, `lintDebug`, `testReleaseUnitTest`, `lintRelease`, `licenseeAndroidRelease`, `assembleRelease`, `assembleDebug`) |
| Older branches / forks | Not supported | Rebase onto `main` or upgrade to the latest release before reporting issues |

---

## Security Architecture

PresenceForge enforces the following verifiable boundaries in source code and CI:

| Layer | Implemented Control |
| :--- | :--- |
| **Discord Authentication** | Uses only your numeric Discord Application ID, local Discord IPC, and optional official **Discord OAuth2 PKCE (`S256`)** (`openid identify sdk.social_layer_presence` / `identify`). OAuth tokens are encrypted on-device with Android Keystore (`AES/GCM/NoPadding`, `setRandomizedEncryptionRequired(true)`), exchanged strictly over `HttpsURLConnection` (`useCaches = false`, `Cache-Control: no-store`, redirects disabled), guarded against Recents intent replay (`FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY`), never persisted on failed profile lookup, never uploaded to an app-owned server, and omitted from backups/logs. Never asks for Discord passwords or user tokens. |
| **Network, Intent & SSRF / DNS-Rebinding Defense** | `usesCleartextTraffic="false"` and `network_security_config.xml` block cleartext HTTP. `ImageUrlValidator`, Coil's `SafeImageHttpClient`, and `NowPlayingInfo.artUri` validation require HTTPS port 443, reject URL credentials, bypass local proxies (`Proxy.NO_PROXY`), filter non-global IANA IPv4/IPv6 special-purpose ranges (RFC 6890 / 8190 / 9602 / 9637 / 9780), verify connected peer IPs across DNS, TCP connect, and pre-TLS socket wrapping, block HTTPS-to-HTTP redirect downgrades, and cap responses at 10 MB. External links route through `SafeBrowserLauncher` (strict HTTPS + `CATEGORY_BROWSABLE`). |
| **App Hardening & Local Storage Isolation** | Release APKs use modern **APK Signature Scheme v2 + v3** (legacy v1 disabled), R8 minification/shrinking with `Log.v/d` stripped, StrandHogg `taskAffinity=""` protection on `MainActivity`, zero high-risk permissions (`QUERY_ALL_PACKAGES`, `REQUEST_INSTALL_PACKAGES`, `SYSTEM_ALERT_WINDOW`, `BIND_ACCESSIBILITY_SERVICE`), and `tools:node="remove"` stripping unneeded SDK voice/Bluetooth permissions. `android:allowBackup="false"`, `backup_rules.xml`, and Android 12+ `data_extraction_rules.xml` exclude private storage, Room DB, and encrypted OAuth prefs from cloud backups and device-to-device transfers. |
| **Artwork Manifest Integrity** | `ArtworkManifestCatalog` validates `manifest.json` schema, base URL (`https://phaindcrd.github.io/PresenceForge-assets/assets/`), safe paths, dimensions, file-size budgets, and unique SHA-256 digests while rejecting synthetic `tpl_*`/`badge_*` overrides and redirecting retired legacy preset keys to authentic curated artwork. |
| **Supply Chain & Repository Security** | `discord_partner_sdk.aar` is gitignored and SHA-256 verified in CI. Open-source dependency licenses are audited on every release build via **Cash App Licensee**. Repository protections include GitHub Private Vulnerability Reporting, Secret Scanning with Push Protection, Dependabot alerts and automated updates (`.github/dependabot.yml`), `CODEOWNERS`, and `persist-credentials: false` on workflow checkouts. |

---

## Reporting a Vulnerability

Report suspected vulnerabilities privately through GitHub:

1. **GitHub Private Vulnerability Reporting:** Use **Security &rarr; Advisories &rarr; Report a vulnerability** in this repository.
2. **Maintainer contact:** [github.com/Phaindcrd](https://github.com/Phaindcrd)

### Recommended Report Details

- Affected component, file path, or native bridge boundary and realistic impact.
- Commit SHA or build version (`v1.0`), device model, and Android API level (if applicable).
- Minimal reproduction steps and sanitized logs (never include passwords, Discord user tokens, OAuth tokens, signing keys, or private user data).

---

## Scope & Response Policy

- **In scope:** PresenceForge Android source (`:app`, `:engine`), native JNI bridge (`discord_jni.cpp`), public artwork manifest pipeline (`tools/assets-pipeline/`), GitHub Actions workflows, and Gradle/license configuration.
- **Out of scope:** Issues exclusively inside Discord's Android client, Discord backend services, GitHub infrastructure, or third-party image hosts (please report those directly to their respective vendors).
- **Response expectations:** Reports are triaged on a best-effort basis by the maintainer. No fixed SLA or bounty is guaranteed; please allow reasonable time for coordinated triage and disclosure.

---

## Secret Hygiene for Contributors

> [!WARNING]
> Pull requests containing proprietary SDK binaries, keystores, tokens, or local environment secrets will be rejected immediately.

- Never commit `engine/libs/discord_partner_sdk.aar` or any proprietary Discord Social SDK headers/binaries.
- Keep CI tokens and signing secrets strictly in scoped GitHub Actions secrets.
- Never commit `.jks` / `.keystore` files, signing passwords, private keys, or `local.properties`.
- Inspect `git diff` carefully before pushing or opening a pull request.
