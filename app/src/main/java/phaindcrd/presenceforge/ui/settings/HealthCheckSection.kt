package phaindcrd.presenceforge.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.domain.PresetTransfer
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.service.DiagnosticsLogger
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.PresenceKeeperService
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HealthCheckSection(appId: Long, restoreOnBoot: Boolean, onToggleRestoreOnBoot: (Boolean) -> Unit) {
    val semantic = LocalPresenceColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val keeper by PresenceKeeperService.snapshot.collectAsStateWithLifecycle()
    val lastError by DiagnosticsLogger.lastError.collectAsStateWithLifecycle()
    val discordInstalled = remember { DiscordSdkAndroidBridge.isDiscordInstalled(context) }
    val discordVer = remember { DiscordSdkAndroidBridge.getDiscordVersionName(context) ?: "?" }

    var ignoringBattery by remember(context) { mutableStateOf(queryIgnoringBatteryOptimizations(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                ignoringBattery = queryIgnoringBatteryOptimizations(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    ThemedCard {
        Text(stringResource(R.string.health_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        HealthRowItem(
            label = stringResource(R.string.health_discord_app),
            value = if (discordInstalled) stringResource(R.string.health_installed, discordVer) else stringResource(R.string.health_missing),
            severity = HealthSeverityMapper.forRequiredApp(discordInstalled)
        )
        HealthRowItem(
            label = stringResource(R.string.health_sdk_aar),
            value = if (DiscordSdkAndroidBridge.isSdkBundled) stringResource(R.string.health_bundled) else stringResource(R.string.health_fake_mode),
            severity = HealthSeverityMapper.forOptionalSetup(DiscordSdkAndroidBridge.isSdkBundled)
        )
        HealthRowItem(
            label = stringResource(R.string.health_sdk_attached),
            value = if (DiscordSdkAndroidBridge.isActivityAttached) stringResource(R.string.health_yes) else stringResource(R.string.health_no),
            severity = HealthSeverityMapper.forOptionalSetup(DiscordSdkAndroidBridge.isActivityAttached)
        )
        HealthRowItem(
            label = stringResource(R.string.health_app_id),
            value = if (appId > 0L) "$appId" else stringResource(R.string.health_not_set),
            severity = HealthSeverityMapper.forOptionalSetup(appId > 0L)
        )
        HealthRowItem(
            label = stringResource(R.string.health_keeper),
            value = "${keeper.status.name} · ${keeper.activeTitle}",
            severity = HealthSeverityMapper.forKeeperStatus(keeper.status)
        )
        HealthRowItem(
            label = stringResource(R.string.health_battery),
            value = when (ignoringBattery) {
                true -> stringResource(R.string.health_battery_exempt)
                false -> stringResource(R.string.health_battery_enabled)
                null -> stringResource(R.string.health_battery_unknown)
            },
            severity = HealthSeverityMapper.forBatteryOptimization(ignoringBattery)
        )

        lastError?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, color = semantic.error, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.health_account_guide), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.health_restore_boot), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(checked = restoreOnBoot, onCheckedChange = onToggleRestoreOnBoot)
        }
        Spacer(Modifier.height(4.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                OutlinedButton(onClick = { notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS) }, shape = MaterialTheme.shapes.small) {
                    Text(stringResource(R.string.health_btn_notifs), maxLines = 1)
                }
            }
            OutlinedButton(
                onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } },
                shape = MaterialTheme.shapes.small
            ) {
                Text(stringResource(R.string.health_btn_battery), maxLines = 1)
            }
            OutlinedButton(
                onClick = { PresetTransfer.shareText(context, "Diagnostics", DiagnosticsLogger.exportText().ifBlank { "No logs." }) },
                shape = MaterialTheme.shapes.small
            ) {
                Text(stringResource(R.string.health_btn_logs), maxLines = 1)
            }
        }
    }
}

@Composable
private fun HealthRowItem(label: String, value: String, severity: HealthSeverity) {
    val semantic = LocalPresenceColors.current
    val tone = when (severity) {
        HealthSeverity.SUCCESS -> semantic.success
        HealthSeverity.WARNING -> semantic.warning
        HealthSeverity.ERROR -> semantic.error
        HealthSeverity.NEUTRAL -> semantic.mutedText
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText, modifier = Modifier.weight(1f))
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = tone,
            modifier = Modifier
                .background(tone.copy(alpha = 0.14f), MaterialTheme.shapes.extraSmall)
                .padding(horizontal = 8.dp, vertical = 2.dp)
        )
    }
}
