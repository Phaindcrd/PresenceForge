package phaindcrd.presenceforge.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.BuildConfig
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.service.*
import phaindcrd.presenceforge.ui.theme.*

enum class HealthSeverity { SUCCESS, WARNING, ERROR, NEUTRAL }

object HealthSeverityMapper {
    fun forKeeperStatus(status: KeeperPublishStatus): HealthSeverity = when (status) {
        KeeperPublishStatus.LIVE -> HealthSeverity.SUCCESS
        KeeperPublishStatus.ERROR -> HealthSeverity.ERROR
        KeeperPublishStatus.CONNECTING,
        KeeperPublishStatus.PUBLISHING,
        KeeperPublishStatus.CLEARING,
        KeeperPublishStatus.PAUSED -> HealthSeverity.WARNING
        KeeperPublishStatus.OFF -> HealthSeverity.NEUTRAL
    }

    /**
     * `ignoringOptimizations == true` means Android battery optimization is DISABLED (exempt) -> SUCCESS.
     * `ignoringOptimizations == false` means Android battery optimization is ENABLED -> WARNING.
     * `null` means status could not be queried -> NEUTRAL.
     */
    fun forBatteryOptimization(ignoringOptimizations: Boolean?): HealthSeverity = when (ignoringOptimizations) {
        true -> HealthSeverity.SUCCESS
        false -> HealthSeverity.WARNING
        null -> HealthSeverity.NEUTRAL
    }

    fun forOptionalSetup(configured: Boolean): HealthSeverity =
        if (configured) HealthSeverity.SUCCESS else HealthSeverity.WARNING

    fun forRequiredApp(installed: Boolean): HealthSeverity =
        if (installed) HealthSeverity.SUCCESS else HealthSeverity.ERROR
}

private fun queryIgnoringBatteryOptimizations(context: Context): Boolean? = runCatching {
    context.getSystemService(PowerManager::class.java)
        ?.isIgnoringBatteryOptimizations(context.packageName)
}.getOrNull()

private fun queryPostNotificationsGranted(context: Context): Boolean? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
    return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HealthCheckSection(
    appId: Long,
    restoreOnBoot: Boolean,
    onToggleRestoreOnBoot: (Boolean) -> Unit,
    useRealSdk: Boolean = DiscordSdkAndroidBridge.isSdkBundled,
    diagCheckRunning: Boolean = false,
    localConfigCheck: Pair<Boolean?, String?> = null to null,
    artworkCheck: Pair<DiagCheckStatus, String?> = DiagCheckStatus.UNKNOWN to null,
    onRunDiagnostics: () -> Unit = {},
    onRetrySync: () -> Unit = {}
) {
    val semantic = LocalPresenceColors.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val keeper by PresenceKeeperService.snapshot.collectAsStateWithLifecycle()
    val lastError by DiagnosticsLogger.lastError.collectAsStateWithLifecycle()
    val lastPublishedAtMs by DiagnosticsLogger.lastPublishedAtMs.collectAsStateWithLifecycle()
    val logEntries by DiagnosticsLogger.entries.collectAsStateWithLifecycle()

    var discordInstalled by remember(context) { mutableStateOf<Boolean?>(DiscordSdkAndroidBridge.isDiscordInstalled(context)) }
    var discordVer by remember(context) { mutableStateOf(DiscordSdkAndroidBridge.getDiscordVersionName(context)) }
    var ignoringBattery by remember(context) { mutableStateOf(queryIgnoringBatteryOptimizations(context)) }
    var postNotifGranted by remember(context) { mutableStateOf(queryPostNotificationsGranted(context)) }
    var usageGranted by remember(context) { mutableStateOf(DeviceContextProvider.hasUsageStatsPermission(context)) }
    var mediaGranted by remember(context) { mutableStateOf(MediaMonitorService.isNotificationAccessGranted(context)) }

    var logsExpanded by rememberSaveable { mutableStateOf(false) }
    var diagBanner by remember { mutableStateOf<String?>(null) }
    val healthEggController = remember { HealthCheckEasterEggController() }
    var healthEggRemaining by remember { mutableIntStateOf(0) }
    var showHealthEasterEgg by rememberSaveable { mutableStateOf(false) }

    fun refreshRuntimeChecks() {
        discordInstalled = DiscordSdkAndroidBridge.isDiscordInstalled(context)
        discordVer = DiscordSdkAndroidBridge.getDiscordVersionName(context)
        ignoringBattery = queryIgnoringBatteryOptimizations(context)
        postNotifGranted = queryPostNotificationsGranted(context)
        usageGranted = DeviceContextProvider.hasUsageStatsPermission(context)
        mediaGranted = MediaMonitorService.isNotificationAccessGranted(context)
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshRuntimeChecks()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        postNotifGranted = granted
    }

    val essentialCodes = remember {
        setOf(
            "DIAG_DISCORD_APP",
            "DIAG_SDK_MODE",
            "DIAG_SDK_ATTACH",
            "DIAG_APP_ID",
            "DIAG_RP_SYNC",
            "DIAG_PERM_NOTIF",
            "DIAG_PERM_BATTERY"
        )
    }

    val checks = remember(
        discordInstalled, discordVer, useRealSdk, appId, keeper, lastPublishedAtMs,
        postNotifGranted, ignoringBattery, usageGranted, mediaGranted, localConfigCheck, artworkCheck
    ) {
        DiagnosticsEvaluator.evaluate(
            DiagnosticsInput(
                discordInstalled = discordInstalled,
                discordVersion = discordVer,
                sdkBundled = DiscordSdkAndroidBridge.isSdkBundled,
                sdkActivityAttached = DiscordSdkAndroidBridge.isActivityAttached,
                useRealSdk = useRealSdk,
                appId = appId,
                keeperStatus = keeper.status,
                keeperMessage = keeper.statusMessage,
                keeperSimulated = keeper.isSimulatedMode,
                lastPublishedAtMs = lastPublishedAtMs,
                postNotificationsGranted = postNotifGranted,
                ignoringBatteryOptimizations = ignoringBattery,
                usageAccessGranted = usageGranted,
                notificationListenerGranted = mediaGranted,
                localConfigIntegrityOk = localConfigCheck.first,
                localConfigSummary = localConfigCheck.second,
                artworkCheckStatus = artworkCheck.first,
                artworkCheckSummary = artworkCheck.second
            )
        )
    }

    val visibleChecks = remember(checks) {
        checks.filter { item ->
            item.code in essentialCodes &&
                !(item.code == "DIAG_PERM_NOTIF" && Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU)
        }
    }

    fun buildSafeDiagnosticsHeader(): String = buildString {
        appendLine("PresenceForge Diagnostics (no tokens/credentials)")
        appendLine("App: v${BuildConfig.VERSION_NAME} (${BuildConfig.BUILD_TYPE})")
        appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        checks.forEach { c ->
            appendLine("[${c.status.name}] ${c.code}: ${c.summary}")
        }
    }.trim()

    if (showHealthEasterEgg) {
        HealthCheckEasterEggDialog(onDismiss = { showHealthEasterEgg = false })
    }

    ThemedCard {
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.health_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    text = "v${BuildConfig.VERSION_NAME} · Android ${Build.VERSION.RELEASE}",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.mutedText
                )
            }
            PresenceOutlinedButton(
                text = stringResource(if (diagCheckRunning) R.string.diag_running else R.string.diag_run_checks),
                onClick = {
                    refreshRuntimeChecks()
                    onRunDiagnostics()
                    when (val outcome = healthEggController.onRunChecksClicked()) {
                        HealthCheckButtonOutcome.RunNormalChecks -> {
                            healthEggRemaining = 0
                        }
                        is HealthCheckButtonOutcome.ShowCountdown -> {
                            healthEggRemaining = outcome.remainingTaps
                        }
                        HealthCheckButtonOutcome.OpenEasterEggDialog -> {
                            healthEggRemaining = 0
                            diagBanner = null
                            showHealthEasterEgg = true
                        }
                    }
                },
                loading = diagCheckRunning,
                compact = true
            )
        }
        MotionAwareAnimatedVisibility(visible = healthEggRemaining > 0) {
            Text(
                text = stringResource(R.string.diag_egg_countdown, healthEggRemaining),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
        Spacer(Modifier.height(6.dp))

        visibleChecks.forEach { item ->
            DiagnosticCheckRow(
                item = item,
                onAction = { kind ->
                    when (kind) {
                        DiagActionKind.OPEN_NOTIFICATIONS -> {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        }
                        DiagActionKind.OPEN_BATTERY_SETTINGS -> {
                            runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
                        }
                        DiagActionKind.OPEN_USAGE_ACCESS -> {
                            runCatching { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }
                        }
                        DiagActionKind.OPEN_NOTIFICATION_LISTENER -> {
                            runCatching { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
                        }
                        DiagActionKind.RETRY_SYNC -> onRetrySync()
                        DiagActionKind.NONE -> Unit
                    }
                }
            )
        }

        lastError?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, color = semantic.error, style = MaterialTheme.typography.labelSmall)
        }
        diagBanner?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, color = semantic.mutedText, style = MaterialTheme.typography.labelSmall)
        }

        Spacer(Modifier.height(4.dp))
        HorizontalDivider(color = semantic.border.copy(alpha = 0.5f))
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.health_restore_boot), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(checked = restoreOnBoot, onCheckedChange = onToggleRestoreOnBoot)
        }
        Spacer(Modifier.height(4.dp))
        val shareDiagTitle = stringResource(R.string.diag_share_title)
        val noShareAppMsg = stringResource(R.string.diag_no_share_app)
        val logsClearedMsg = stringResource(R.string.diag_logs_cleared)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PresenceOutlinedButton(
                text = stringResource(R.string.diag_view_logs, logEntries.size),
                onClick = { logsExpanded = !logsExpanded },
                compact = true
            )
            PresenceOutlinedButton(
                text = stringResource(R.string.diag_copy_logs),
                onClick = {
                    val report = DiagnosticsLogger.exportText(buildSafeDiagnosticsHeader())
                    clipboard.setText(AnnotatedString(report))
                    diagBanner = context.getString(R.string.diag_copied_banner, logEntries.size)
                },
                compact = true
            )
            PresenceOutlinedButton(
                text = stringResource(R.string.health_btn_logs),
                onClick = {
                    val report = DiagnosticsLogger.exportText(buildSafeDiagnosticsHeader())
                    if (!PresetTransfer.shareText(context, shareDiagTitle, report)) {
                        diagBanner = noShareAppMsg
                    }
                },
                compact = true
            )
        }

        MotionAwareAnimatedVisibility(visible = logsExpanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp)
                    .background(semantic.elevatedSurface, MaterialTheme.shapes.small)
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                    Text(stringResource(R.string.diag_view_logs, logEntries.size), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = {
                        DiagnosticsLogger.clearLogs()
                        diagBanner = logsClearedMsg
                    }) {
                        Text(stringResource(R.string.diag_clear_logs))
                    }
                }
                if (logEntries.isEmpty()) {
                    Text(stringResource(R.string.diag_logs_empty), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
                } else {
                    logEntries.asReversed().take(30).forEach { entry ->
                        val entryColor = when (entry.severity) {
                            DiagSeverity.ERROR -> semantic.error
                            DiagSeverity.WARN -> semantic.warning
                            DiagSeverity.INFO -> semantic.mutedText
                        }
                        Text(
                            text = "${entry.formattedTime.substringAfter(' ')} [${entry.severity.name}/${entry.code}] ${entry.message}",
                            style = MaterialTheme.typography.labelSmall,
                            color = entryColor
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticCheckRow(
    item: DiagnosticCheckItem,
    onAction: (DiagActionKind) -> Unit
) {
    val semantic = LocalPresenceColors.current
    val (badgeText, tone) = when (item.status) {
        DiagCheckStatus.OK -> stringResource(R.string.diag_badge_ok) to semantic.success
        DiagCheckStatus.WARNING -> stringResource(R.string.diag_badge_warn) to semantic.warning
        DiagCheckStatus.ERROR -> stringResource(R.string.diag_badge_error) to semantic.error
        DiagCheckStatus.UNKNOWN -> stringResource(R.string.diag_badge_unknown) to semantic.mutedText
    }
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(item.title, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold)
                Text(item.summary, style = MaterialTheme.typography.labelSmall, color = semantic.mutedText)
            }
            PresenceStatusBadge(label = badgeText, color = tone)
        }
        if (item.status != DiagCheckStatus.OK && item.actionKind != DiagActionKind.NONE) {
            val btnLabel = when (item.actionKind) {
                DiagActionKind.RETRY_SYNC -> stringResource(R.string.diag_retry_sync)
                DiagActionKind.OPEN_NOTIFICATIONS -> stringResource(R.string.health_btn_notifs)
                DiagActionKind.OPEN_BATTERY_SETTINGS -> stringResource(R.string.health_btn_battery)
                DiagActionKind.OPEN_USAGE_ACCESS -> stringResource(R.string.diag_open_usage)
                DiagActionKind.OPEN_NOTIFICATION_LISTENER -> stringResource(R.string.diag_open_media)
                DiagActionKind.NONE -> ""
            }
            if (btnLabel.isNotEmpty()) {
                PresenceOutlinedButton(
                    text = btnLabel,
                    onClick = { onAction(item.actionKind) },
                    compact = true
                )
            }
        }
    }
}
