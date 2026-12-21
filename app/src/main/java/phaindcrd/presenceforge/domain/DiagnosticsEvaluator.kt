package phaindcrd.presenceforge.domain

import phaindcrd.presenceforge.service.KeeperPublishStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class DiagCheckStatus { OK, WARNING, ERROR, UNKNOWN }

enum class DiagActionKind {
    NONE,
    OPEN_NOTIFICATIONS,
    OPEN_BATTERY_SETTINGS,
    OPEN_USAGE_ACCESS,
    OPEN_NOTIFICATION_LISTENER,
    RETRY_SYNC
}

data class DiagnosticCheckItem(
    val code: String,
    val title: String,
    val status: DiagCheckStatus,
    val summary: String,
    val verifiedCause: String? = null,
    val likelyCause: String? = null,
    val actionHint: String? = null,
    val actionKind: DiagActionKind = DiagActionKind.NONE
)

data class DiagnosticsInput(
    val discordInstalled: Boolean?,
    val discordVersion: String? = null,
    val sdkBundled: Boolean,
    val sdkActivityAttached: Boolean,
    val useRealSdk: Boolean,
    val appId: Long,
    val keeperStatus: KeeperPublishStatus,
    val keeperMessage: String = "",
    val keeperSimulated: Boolean = false,
    val lastPublishedAtMs: Long? = null,
    val postNotificationsGranted: Boolean? = null, // null when API < 33 (not runtime-gated)
    val ignoringBatteryOptimizations: Boolean? = null,
    val usageAccessGranted: Boolean? = null,
    val notificationListenerGranted: Boolean? = null,
    val localConfigIntegrityOk: Boolean? = null,
    val localConfigSummary: String? = null,
    val artworkCheckStatus: DiagCheckStatus = DiagCheckStatus.UNKNOWN,
    val artworkCheckSummary: String? = null
)

/**
 * Pure, evidence-based Diagnostics evaluator.
 * Never reports OK unless the underlying check is backed by verifiable state.
 */
object DiagnosticsEvaluator {
    fun evaluate(input: DiagnosticsInput): List<DiagnosticCheckItem> {
        val items = mutableListOf<DiagnosticCheckItem>()

        // 1. Discord Android app
        items += when (input.discordInstalled) {
            true -> DiagnosticCheckItem(
                code = "DIAG_DISCORD_APP",
                title = "Discord App",
                status = DiagCheckStatus.OK,
                summary = "Installed (${input.discordVersion.orEmpty().ifBlank { "unknown version" }})"
            )
            false -> DiagnosticCheckItem(
                code = "DIAG_DISCORD_APP",
                title = "Discord App",
                status = DiagCheckStatus.ERROR,
                summary = "Not installed",
                verifiedCause = "Package com.discord was not found on this device.",
                actionHint = "Install and sign into the official Discord Android app."
            )
            null -> DiagnosticCheckItem(
                code = "DIAG_DISCORD_APP",
                title = "Discord App",
                status = DiagCheckStatus.UNKNOWN,
                summary = "Could not query package state"
            )
        }

        // 2. Discord Social SDK integration & initialization
        items += when {
            !input.sdkBundled -> DiagnosticCheckItem(
                code = "DIAG_SDK_MODE",
                title = "Discord SDK Integration",
                status = DiagCheckStatus.WARNING,
                summary = "Simulated build (SDK AAR not bundled)",
                verifiedCause = "This build does not include discord_partner_sdk.aar.",
                actionHint = "Rich Presence updates are simulated locally and will not appear on Discord."
            )
            !input.useRealSdk -> DiagnosticCheckItem(
                code = "DIAG_SDK_MODE",
                title = "Discord SDK Integration",
                status = DiagCheckStatus.WARNING,
                summary = "Simulated mode enabled in Settings",
                verifiedCause = "Real Discord SDK toggle is turned off.",
                actionHint = "Enable real Discord SDK in Settings to send real Rich Presence."
            )
            !input.sdkActivityAttached -> DiagnosticCheckItem(
                code = "DIAG_SDK_ATTACH",
                title = "Discord SDK Integration",
                status = DiagCheckStatus.WARNING,
                summary = "SDK bundled, Activity not yet attached",
                verifiedCause = "DiscordSocialSdkInit.setEngineActivity has not attached yet.",
                actionHint = "Return to the main app screen and retry publishing."
            )
            else -> DiagnosticCheckItem(
                code = "DIAG_SDK_MODE",
                title = "Discord SDK Integration",
                status = DiagCheckStatus.OK,
                summary = "SDK bundled & Activity attached"
            )
        }

        // 3. Application ID
        items += if (AppIdValidator.isConfigured(input.appId)) {
            DiagnosticCheckItem(
                code = "DIAG_APP_ID",
                title = "Application ID",
                status = DiagCheckStatus.OK,
                summary = "Configured (${input.appId})"
            )
        } else {
            DiagnosticCheckItem(
                code = "DIAG_APP_ID",
                title = "Application ID",
                status = DiagCheckStatus.ERROR,
                summary = "Not configured",
                verifiedCause = "No valid 17–20 digit Discord Application ID is saved.",
                actionHint = "Create an app in Discord Developer Portal and save its Application ID above."
            )
        }

        // 4. Rich Presence sync status (never claim OK unless genuinely LIVE on real SDK)
        val lastSyncText = input.lastPublishedAtMs?.let {
            SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(it))
        }
        items += when (input.keeperStatus) {
            KeeperPublishStatus.LIVE -> if (input.keeperSimulated) {
                DiagnosticCheckItem(
                    code = "DIAG_RP_SYNC",
                    title = "Rich Presence Sync",
                    status = DiagCheckStatus.WARNING,
                    summary = "Simulated LIVE${lastSyncText?.let { " · last $it" }.orEmpty()}",
                    verifiedCause = "Running in simulated mode; Discord servers are not contacted."
                )
            } else {
                DiagnosticCheckItem(
                    code = "DIAG_RP_SYNC",
                    title = "Rich Presence Sync",
                    status = DiagCheckStatus.OK,
                    summary = "LIVE${lastSyncText?.let { " · last sync $it" }.orEmpty()}"
                )
            }
            KeeperPublishStatus.CONNECTING,
            KeeperPublishStatus.PUBLISHING,
            KeeperPublishStatus.CLEARING,
            KeeperPublishStatus.PAUSED -> DiagnosticCheckItem(
                code = "DIAG_RP_SYNC",
                title = "Rich Presence Sync",
                status = DiagCheckStatus.WARNING,
                summary = "${input.keeperStatus.name}${input.keeperMessage.takeIf { it.isNotBlank() }?.let { " · $it" }.orEmpty()}"
            )
            KeeperPublishStatus.ERROR -> DiagnosticCheckItem(
                code = "DIAG_RP_SYNC",
                title = "Rich Presence Sync",
                status = DiagCheckStatus.ERROR,
                summary = "Last update failed",
                verifiedCause = input.keeperMessage.ifBlank { "SDK returned an error." },
                likelyCause = "Discord app may be closed, logged out, or RPC authorization was declined.",
                actionHint = "Open Discord once, verify Application ID, then tap Retry Sync.",
                actionKind = DiagActionKind.RETRY_SYNC
            )
            KeeperPublishStatus.OFF -> DiagnosticCheckItem(
                code = "DIAG_RP_SYNC",
                title = "Rich Presence Sync",
                status = DiagCheckStatus.UNKNOWN,
                summary = if (lastSyncText != null) "Idle (last sync $lastSyncText)" else "Idle / not started yet"
            )
        }

        // 5. Notification permission (Android 13+)
        items += when (input.postNotificationsGranted) {
            null -> DiagnosticCheckItem(
                code = "DIAG_PERM_NOTIF",
                title = "Notifications Permission",
                status = DiagCheckStatus.OK,
                summary = "Not runtime-restricted on this Android version"
            )
            true -> DiagnosticCheckItem(
                code = "DIAG_PERM_NOTIF",
                title = "Notifications Permission",
                status = DiagCheckStatus.OK,
                summary = "Granted"
            )
            false -> DiagnosticCheckItem(
                code = "DIAG_PERM_NOTIF",
                title = "Notifications Permission",
                status = DiagCheckStatus.WARNING,
                summary = "Denied",
                verifiedCause = "POST_NOTIFICATIONS is not granted.",
                actionHint = "Grant notification access so foreground status & controls stay visible.",
                actionKind = DiagActionKind.OPEN_NOTIFICATIONS
            )
        }

        // 6. Battery optimization
        items += when (input.ignoringBatteryOptimizations) {
            true -> DiagnosticCheckItem(
                code = "DIAG_BATTERY",
                title = "Battery Optimization",
                status = DiagCheckStatus.OK,
                summary = "Exempt (unrestricted)"
            )
            false -> DiagnosticCheckItem(
                code = "DIAG_BATTERY",
                title = "Battery Optimization",
                status = DiagCheckStatus.WARNING,
                summary = "Optimized by Android",
                verifiedCause = "PowerManager reports app is subject to battery optimization.",
                likelyCause = "Android OEM power savers may stop background heartbeats or automation.",
                actionHint = "Optionally exempt PresenceForge in Battery settings if status drops in background.",
                actionKind = DiagActionKind.OPEN_BATTERY_SETTINGS
            )
            null -> DiagnosticCheckItem(
                code = "DIAG_BATTERY",
                title = "Battery Optimization",
                status = DiagCheckStatus.UNKNOWN,
                summary = "Could not query PowerManager"
            )
        }

        // 7. Optional permissions (Usage Access & Notification Listener)
        items += when (input.usageAccessGranted) {
            true -> DiagnosticCheckItem(
                code = "DIAG_PERM_USAGE",
                title = "Usage Access (Optional)",
                status = DiagCheckStatus.OK,
                summary = "Granted for Foreground App rules"
            )
            false -> DiagnosticCheckItem(
                code = "DIAG_PERM_USAGE",
                title = "Usage Access (Optional)",
                status = DiagCheckStatus.UNKNOWN,
                summary = "Not granted (only needed for Foreground App automation)",
                actionKind = DiagActionKind.OPEN_USAGE_ACCESS
            )
            null -> DiagnosticCheckItem(
                code = "DIAG_PERM_USAGE",
                title = "Usage Access (Optional)",
                status = DiagCheckStatus.UNKNOWN,
                summary = "Status unavailable"
            )
        }

        items += when (input.notificationListenerGranted) {
            true -> DiagnosticCheckItem(
                code = "DIAG_PERM_MEDIA",
                title = "Media Listener Access (Optional)",
                status = DiagCheckStatus.OK,
                summary = "Granted for Now Playing rules"
            )
            false -> DiagnosticCheckItem(
                code = "DIAG_PERM_MEDIA",
                title = "Media Listener Access (Optional)",
                status = DiagCheckStatus.UNKNOWN,
                summary = "Not granted (only needed for Now Playing automation)",
                actionKind = DiagActionKind.OPEN_NOTIFICATION_LISTENER
            )
            null -> DiagnosticCheckItem(
                code = "DIAG_PERM_MEDIA",
                title = "Media Listener Access (Optional)",
                status = DiagCheckStatus.UNKNOWN,
                summary = "Status unavailable"
            )
        }

        // 8. Local storage / config integrity (on-demand verifiable check)
        items += when (input.localConfigIntegrityOk) {
            true -> DiagnosticCheckItem(
                code = "DIAG_LOCAL_CONFIG",
                title = "Local Storage & Config",
                status = DiagCheckStatus.OK,
                summary = input.localConfigSummary.orEmpty().ifBlank { "Room & saved draft verified" }
            )
            false -> DiagnosticCheckItem(
                code = "DIAG_LOCAL_CONFIG",
                title = "Local Storage & Config",
                status = DiagCheckStatus.ERROR,
                summary = input.localConfigSummary.orEmpty().ifBlank { "Config validation failed" },
                verifiedCause = input.localConfigSummary
            )
            null -> DiagnosticCheckItem(
                code = "DIAG_LOCAL_CONFIG",
                title = "Local Storage & Config",
                status = DiagCheckStatus.UNKNOWN,
                summary = "Not checked yet — tap Run checks"
            )
        }

        // 9. Artwork URL check (on-demand only, never continuous network polling)
        items += DiagnosticCheckItem(
            code = "DIAG_ARTWORK_URL",
            title = "Active Artwork Check",
            status = input.artworkCheckStatus,
            summary = input.artworkCheckSummary.orEmpty().ifBlank { "Not checked yet — tap Run checks" }
        )

        return items
    }
}
