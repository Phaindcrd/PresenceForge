# Third-Party Licenses and Notices

PresenceForge uses open-source third-party libraries and integrates the proprietary Discord Social SDK. Each component remains subject to its own license and terms.

## PresenceForge source code

The [MIT License](LICENSE) applies only to project-owned source code that the project is authorized to license under those terms. It does not replace or override the licenses of third-party components.

## Discord Social SDK (Proprietary)

The **Discord Social SDK** (`1.11.24259`, `discord_partner_sdk.aar`) is a separately governed proprietary component and is not covered by the MIT License.

- Obtain the SDK through an authorized [Discord Developer Portal](https://discord.com/developers/applications) account.
- Review the [Discord Social SDK Terms](https://support-dev.discord.com/hc/en-us/articles/30225844245271-Discord-Social-SDK-Terms).
- Do not redistribute the SDK binary unless its applicable terms explicitly permit it.
- The SDK AAR is intentionally excluded from this public repository.

## Open-source dependencies (Cash App Licensee audit)

Release dependency licenses are validated automatically on every CI run using **Cash App Licensee `1.14.0`** (`gradle licenseeAndroidRelease --no-daemon`), configured in `app/build.gradle.kts` to allow only:

- [Apache License 2.0](https://www.apache.org/licenses/LICENSE-2.0) (`Apache-2.0`)
- [BSD 3-Clause License](https://opensource.org/license/bsd-3-clause) (`BSD-3-Clause`)

Direct dependency families declared in `gradle/libs.versions.toml` include:

- **AndroidX & Jetpack:** Core KTX, AppCompat, Lifecycle, Activity Compose, Navigation Compose, WorkManager, Room, DataStore, Glance AppWidget, and Jetpack Compose / Material 3 (`compose-bom`).
- **Kotlin:** Kotlin standard library, `kotlinx-coroutines`, and `kotlinx-serialization-json`.
- **Dependency Injection:** Dagger Hilt & KSP.
- **Media & Utilities:** Coil (`coil-compose`, `coil-gif`), ZXing Core (`com.google.zxing:core`).
- **Testing:** JUnit 4, `kotlinx-coroutines-test`.

Any transitive dependency with an unapproved or missing SPDX license causes `licenseeAndroidRelease` in CI to fail. This summary is an inventory of declared dependencies and CI license policy, not a substitute for reviewing full upstream license texts and fulfilling attribution requirements when distributing signed builds.

## Updates

Update this file whenever direct dependencies, allowed SPDX policies, or SDK terms change.
