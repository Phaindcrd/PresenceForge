# Security Policy

## Supported Versions

Security fixes target the active `main` development branch as PresenceForge prepares for its `v1.0.0` release. Do not assume an official signed production release is available until it is published on the [GitHub Releases](https://github.com/Phaindcrd/PresenceForge/releases) page.

| Version / Branch | Security Support | Notes |
| --- | --- | --- |
| `main` (pre-release `v1.0`) | Supported | Continuously validated by CI (`testDebugUnitTest`, `lintDebug`, `testReleaseUnitTest`, `lintRelease`, `licenseeAndroidRelease`, `assembleRelease`, `assembleDebug`) |
| Older feature branches / forks | Not supported | Rebase onto `main` before reporting issues |

---

## Security Architecture Summary

PresenceForge implements the following verifiable controls in source code:

- **No Discord passwords or user tokens:** Rich Presence publishing and account tracking use only your numeric Discord Application ID and local IPC via the official Discord Social SDK (`Client::UpdateRichPresence` and `Client::GetDiscordClientConnectedUser`).
- **HTTPS-only & SSRF / DNS-rebinding defense:** `usesCleartextTraffic="false"` and `network_security_config.xml` block cleartext HTTP. Both `ImageUrlValidator` and Coil's `SafeImageHttpClient` enforce HTTPS port 443, reject URL credentials, bypass local proxies (`Proxy.NO_PROXY`), filter non-global IANA IPv4/IPv6 special-purpose ranges (RFC 6890 / RFC 8190 / RFC 9602 / RFC 9637 / RFC 9780), validate connected peer IPs before TCP/TLS, cap responses at 10 MB, and block HTTPS-to-HTTP redirect downgrades.
- **Local-file & backup isolation:** `android:allowBackup="false"` is set in the manifest; local `file://` image rendering in `ManagedAsyncImage` is strictly confined to app-private `library_images` and `local_covers` directories; `DiscordAssetSanitizer` strips all local paths before native SDK calls; SAF backups and diagnostic logs omit secrets, Application IDs, tokens, and private filesystem paths.
- **Public artwork manifest integrity:** `ArtworkManifestCatalog` strictly validates `manifest.json` schema, base URL (`https://phaindcrd.github.io/PresenceForge-assets/assets/`), safe paths, dimensions, file-size budgets, and unique SHA-256 hashes without overwriting the 46 immutable baseline PNG keys.
- **Supply-chain & proprietary SDK isolation:** `discord_partner_sdk.aar` is excluded from Git and SHA-256 verified in CI; open-source dependencies are checked on every build via Cash App Licensee.

---

## Reporting a Vulnerability

Please report suspected security vulnerabilities privately to the repository maintainer through GitHub:

- **GitHub Private Vulnerability Reporting:** Use the **Security &rarr; Advisories &rarr; Report a vulnerability** action in this repository if enabled.
- **Maintainer profile:** https://github.com/Phaindcrd

Please coordinate privately before disclosing technical details or exploit steps publicly.

### What to Include

- A concise description of the vulnerability, affected component/file, and realistic impact.
- Affected commit SHA or build version, device model, and Android API level (where relevant).
- Minimal reproduction steps and sanitized logs (never include real passwords, Discord user tokens, OAuth tokens, signing keys, or private user data).

---

## Scope & Response Expectations

- **In scope:** PresenceForge Android source code (`:app`, `:engine`), native JNI bridge (`discord_jni.cpp`), public artwork manifest pipeline (`tools/assets-pipeline/`), GitHub Actions workflows, and dependency/license configuration.
- **Out of scope:** Vulnerabilities exclusively inside Discord's Android client, Discord's backend services, GitHub infrastructure, or third-party image hosts (please report those directly to their respective vendors as well).
- **Response policy:** The maintainer reviews security reports on a best-effort basis. No fixed SLA or bounty is guaranteed; please allow reasonable time for triage and coordinated disclosure.

---

## Protecting Project Secrets

Contributors and maintainers must adhere to the following rules:

- Never commit `engine/libs/discord_partner_sdk.aar` or any proprietary Discord Social SDK headers/binaries to the public repository.
- Keep CI tokens and signing secrets strictly in scoped GitHub Actions secrets—never hardcode credentials in Gradle scripts, workflows, or tests.
- Never commit release keystores (`.jks` / `.keystore`), signing passwords, private keys, or `local.properties`.
- Review `git diff` and build artifacts carefully before pushing or opening a pull request.
