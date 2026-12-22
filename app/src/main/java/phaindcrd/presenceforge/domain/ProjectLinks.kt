package phaindcrd.presenceforge.domain

/**
 * Single source of truth for verified external PresenceForge project URLs
 * shared between the in-app About screen, UpdateChecker, and README.md.
 */
object ProjectLinks {
    const val MAINTAINER = "Phaindcrd"
    const val LICENSE_SPDX = "MIT"
    const val REPOSITORY = "https://github.com/Phaindcrd/PresenceForge"
    const val RELEASES = "$REPOSITORY/releases"
    const val ISSUES = "$REPOSITORY/issues"
    const val PRIVACY_POLICY = "$REPOSITORY/blob/main/PRIVACY.md"
    const val SECURITY_POLICY = "$REPOSITORY/blob/main/SECURITY.md"
    const val CHANGELOG = "$REPOSITORY/blob/main/CHANGELOG.md"
    const val SUPPORT = "$REPOSITORY/blob/main/SUPPORT.md"
    const val CONTRIBUTING = "$REPOSITORY/blob/main/CONTRIBUTING.md"
    const val LICENSE_FILE = "$REPOSITORY/blob/main/LICENSE"
    const val THIRD_PARTY_LICENSES = "$REPOSITORY/blob/main/THIRD_PARTY_LICENSES.md"

    val allUrls: List<String> = listOf(
        REPOSITORY,
        RELEASES,
        ISSUES,
        PRIVACY_POLICY,
        SECURITY_POLICY,
        CHANGELOG,
        SUPPORT,
        CONTRIBUTING,
        LICENSE_FILE,
        THIRD_PARTY_LICENSES
    )
}

/**
 * Formats non-sensitive application build and runtime metadata for user-initiated clipboard copy
 * from the About screen (for example when filing a GitHub issue).
 * Never includes Discord Application IDs, tokens, credentials, or private device file paths.
 */
object AboutBuildInfoFormatter {
    fun format(
        versionName: String,
        versionCode: Int,
        buildType: String,
        applicationId: String,
        sdkBundled: Boolean,
        androidRelease: String,
        androidSdkInt: Int
    ): String {
        val sdkState = if (sdkBundled) "Bundled" else "Not bundled"
        return buildString {
            appendLine("PresenceForge v$versionName (code $versionCode, $buildType)")
            appendLine("Package: $applicationId")
            appendLine("Discord Social SDK: $sdkState")
            append("Android: $androidRelease (API $androidSdkInt)")
        }
    }
}
