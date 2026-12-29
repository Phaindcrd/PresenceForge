<div align="center">
  <sub><a href="README.md">README</a> &nbsp;&middot;&nbsp; <a href="SECURITY.md">Security</a> &nbsp;&middot;&nbsp; <a href="PRIVACY.md">Privacy</a> &nbsp;&middot;&nbsp; <a href="CONTRIBUTING.md">Contributing</a> &nbsp;&middot;&nbsp; <a href="SUPPORT.md">Support</a> &nbsp;&middot;&nbsp; <a href="CHANGELOG.md">Changelog</a> &nbsp;&middot;&nbsp; <a href="CODE_OF_CONDUCT.md">Code of Conduct</a> &nbsp;&middot;&nbsp; <strong>Licenses</strong></sub>
</div>

# Third-Party Licenses & Notices

PresenceForge combines project-owned open-source code, audited open-source dependencies, and the proprietary Discord Social SDK. Each component remains governed by its own license terms.

---

## License Summary

| Component | License / Governance | Distribution in This Repo |
| :--- | :--- | :--- |
| **PresenceForge source code** | [MIT License](LICENSE) | Included (project-owned source only) |
| **Discord Social SDK (`1.11.24259`)** | Proprietary ([Discord Social SDK Terms](https://support-dev.discord.com/hc/en-us/articles/30225844245271-Discord-Social-SDK-Terms)) | **Excluded** (`engine/libs/discord_partner_sdk.aar` is gitignored) |
| **Open-source dependencies** | `Apache-2.0` / `BSD-3-Clause` (enforced by Cash App Licensee) | Resolved from upstream repositories at build time |

---

## PresenceForge Source Code

The [MIT License](LICENSE) applies solely to project-owned source code that the project is authorized to license under those terms. It does not replace or override the licenses of third-party libraries, artwork attributions, or proprietary SDKs.

---

## Discord Social SDK (Proprietary)

The **Discord Social SDK** (`1.11.24259`, `discord_partner_sdk.aar`) is a separately governed proprietary component not covered by the MIT License:

- Obtain the SDK through an authorized [Discord Developer Portal](https://discord.com/developers/applications) account.
- Review the [Discord Social SDK Terms](https://support-dev.discord.com/hc/en-us/articles/30225844245271-Discord-Social-SDK-Terms).
- Do not redistribute the SDK binary unless its applicable terms explicitly permit it.
- The AAR is intentionally excluded from this public repository and SHA-256 verified in CI.

---

## Open-Source Dependencies (Cash App Licensee Audit)

Release dependency licenses are validated automatically on every CI build with **Cash App Licensee `1.14.0`** (`gradle licenseeAndroidRelease --no-daemon`), configured in `app/build.gradle.kts` to permit only:

- [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) (`Apache-2.0`)
- [BSD 3-Clause License](https://opensource.org/license/bsd-3-clause) (`BSD-3-Clause`)

Declared dependency families in `gradle/libs.versions.toml`:

- **AndroidX & Jetpack:** Core KTX, AppCompat, Lifecycle, Activity Compose, Navigation Compose, WorkManager, Room, DataStore, Glance AppWidget, and Jetpack Compose / Material 3 (`compose-bom`).
- **Kotlin:** Kotlin standard library, `kotlinx-coroutines`, and `kotlinx-serialization-json`.
- **Dependency Injection:** Dagger Hilt & KSP.
- **Media & Utilities:** Coil (`coil-compose`, `coil-gif`), ZXing Core (`com.google.zxing:core`).
- **Testing:** JUnit 4, `kotlinx-coroutines-test`.
- **Bundled Fonts:** Nunito & Inter (SIL Open Font License 1.1), Carlito (SIL OFL 1.1), Liberation & DejaVu families.

Any transitive dependency carrying an unapproved or missing SPDX license causes `licenseeAndroidRelease` in CI to fail. This inventory summarizes declared dependencies and CI policy; verify full upstream license texts and attribution requirements whenever distributing signed builds.
