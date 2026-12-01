package phaindcrd.presenceforge.ui.settings

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.domain.PresetTransfer
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.service.DiagnosticsLogger
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.PresenceKeeperService
import phaindcrd.presenceforge.ui.theme.*

@Composable
fun HealthCheckSection(appId: Long, restoreOnBoot: Boolean, onToggleRestoreOnBoot: (Boolean) -> Unit) {
    val semantic = LocalPresenceColors.current
    val context = LocalContext.current
    val keeper by PresenceKeeperService.snapshot.collectAsStateWithLifecycle()
    val lastError by DiagnosticsLogger.lastError.collectAsStateWithLifecycle()
    val discordInstalled = remember { DiscordSdkAndroidBridge.isDiscordInstalled(context) }
    val discordVer = remember { DiscordSdkAndroidBridge.getDiscordVersionName(context) ?: "?" }
    val ignoringBattery = remember {
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: false
    }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    ThemedCard {
        Text(stringResource(R.string.health_title), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        RowItem(stringResource(R.string.health_discord_app), if (discordInstalled) stringResource(R.string.health_installed, discordVer) else stringResource(R.string.health_missing), discordInstalled)
        RowItem(stringResource(R.string.health_sdk_aar), if (DiscordSdkAndroidBridge.isSdkBundled) stringResource(R.string.health_bundled) else stringResource(R.string.health_fake_mode), DiscordSdkAndroidBridge.isSdkBundled)
        RowItem(stringResource(R.string.health_sdk_attached), if (DiscordSdkAndroidBridge.isActivityAttached) stringResource(R.string.health_yes) else stringResource(R.string.health_no), DiscordSdkAndroidBridge.isActivityAttached)
        RowItem(stringResource(R.string.health_app_id), if (appId > 0L) "$appId" else stringResource(R.string.health_not_set), appId > 0L)
        RowItem(stringResource(R.string.health_keeper), "${keeper.status.name} · ${keeper.activeTitle}", keeper.status == KeeperPublishStatus.LIVE)
        RowItem(stringResource(R.string.health_battery), if (ignoringBattery) stringResource(R.string.health_unrestricted) else stringResource(R.string.health_optimized), ignoringBattery)

        lastError?.let {
            Spacer(Modifier.height(4.dp))
            Text(it, color = semantic.error, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.health_account_guide), style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(stringResource(R.string.health_restore_boot), style = MaterialTheme.typography.bodyMedium)
            Switch(checked = restoreOnBoot, onCheckedChange = onToggleRestoreOnBoot)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                OutlinedButton(onClick = { notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text(stringResource(R.string.health_btn_notifs)) }
            }
            OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) { Text(stringResource(R.string.health_btn_battery)) }
            OutlinedButton(onClick = { PresetTransfer.shareText(context, "Diagnostics", DiagnosticsLogger.exportText().ifBlank { "No logs." }) }) { Text(stringResource(R.string.health_btn_logs)) }
        }
    }
}

@Composable
private fun RowItem(label: String, value: String, ok: Boolean) {
    val semantic = LocalPresenceColors.current
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = semantic.mutedText)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = if (ok) semantic.success else semantic.error)
    }
}
