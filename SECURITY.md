<div align="center">
  <sub><a href="README.md">README</a> &nbsp;&middot;&nbsp; <strong>Security</strong> &nbsp;&middot;&nbsp; <a href="PRIVACY.md">Privacy</a> &nbsp;&middot;&nbsp; <a href="CONTRIBUTING.md">Contributing</a> &nbsp;&middot;&nbsp; <a href="SUPPORT.md">Support</a> &nbsp;&middot;&nbsp; <a href="THIRD_PARTY_LICENSES.md">Licenses</a></sub>
</div>

# Security Policy

> [!IMPORTANT]
> Never open a public GitHub issue for a suspected security vulnerability. Coordinate privately with the maintainer so affected users can be protected before details are disclosed.

---

## Supported Versions

Security fixes target the active `main` development branch as PresenceForge prepares for its **`v1.0`** release. Do not assume an official signed production release is available until it is published on [GitHub Releases](https://github.com/Phaindcrd/PresenceForge/releases).

| Version / Branch | Security Support | Verification Baseline |
| :--- | :--- | :--- |
| `main` (`v1.0` pre-release) | Supported | Continuously verified by CI (`testDebugUnitTest`, `lintDebug`, `testReleaseUnitTest`, `lintRelease`, `licenseeAndroidRelease`, `assembleRelease`, `assembleDebug`) |
| Older feature branches / forks | Not supported | Rebase onto `main` before reporting issues |

---

## Security Architecture

PresenceForge enforces the following verifiable boundaries in source code:

| Layer | Implemented Control |
| :--- | :--- |
| **Discord Authentication** | Uses only your numeric Discord Application ID, local Discord IPC, and optional official **Discord OAuth2 PKCE (`S256`)** (`openid identify sdk.social_layer_presence` / `identify`). OAuth tokens are encrypted on-device with Android Keystore (`AES/GCM/NoPadding`), never uploaded to an app-owned server, and omitted from backups/logs. Never asks for Discord passwords or user tokens. |
| **Network & SSRF / DNS-Rebinding Defense** | `usesCleartextTraffic="false"` and `network_security_config.xml` block cleartext HTTP. Both `ImageUrlValidator` and Coil's `SafeImageHttpClient` require HTTPS port 443, reject URL credentials, bypass local proxies (`Proxy.NO_PROXY`), filter non-global IANA IPv4/IPv6 special-purpose ranges (RFC 6890 / 8190 / 9602 / 9637 / 9780), verify connected peer IPs across DNS, TCP connect, and pre-TLS socket wrapping, block HTTPS-to-HTTP redirect downgrades, and cap responses at 10 MB. |
| **Local Storage & Backup Isolation** | `android:allowBackup="false"` is declared in the manifest. Local `file://` rendering in `ManagedAsyncImage` is confined strictly to app-private `library_images` and `local_covers` directories. `DiscordAssetSanitizer` strips all local paths before native SDK calls. SAF backups and diagnostic logs redact secrets, tokens, Application IDs, and private filesystem paths. |
| **Artwork Manifest Integrity** | `ArtworkManifestCatalog` validates `manifest.json` schema, base URL (`https://phaindcrd.github.io/PresenceForge-assets/assets/`), safe paths, dimensions, file-size budgets, and unique SHA-256 digests without allowing overrides of the 46 immutable baseline PNG keys. |
| **Supply Chain & SDK Isolation** | `discord_partner_sdk.aar` is gitignored and SHA-256 verified in CI. Open-source dependency licenses are audited on every release build via **Cash App Licensee**. |

---

## Reporting a Vulnerability

Report suspected vulnerabilities privately through GitHub:

1. **GitHub Private Vulnerability Reporting:** Use **Security &rarr; Advisories &rarr; Report a vulnerability** in this repository (when enabled).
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
