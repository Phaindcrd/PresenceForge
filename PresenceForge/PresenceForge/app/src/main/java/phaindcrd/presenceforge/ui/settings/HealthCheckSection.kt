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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import phaindcrd.presenceforge.domain.PresetTransfer
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.service.DiagnosticsLogger
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.PresenceKeeperService
import phaindcrd.presenceforge.ui.theme.*

@Composable
fun HealthCheckSection(appId: Long, restoreOnBoot: Boolean, onToggleRestoreOnBoot: (Boolean) -> Unit) {
    val context = LocalContext.current
    val keeper by PresenceKeeperService.snapshot.collectAsStateWithLifecycle()
    val lastError by DiagnosticsLogger.lastError.collectAsStateWithLifecycle()
    val discordInstalled = remember { DiscordSdkAndroidBridge.isDiscordInstalled(context) }
    val discordVer = remember { DiscordSdkAndroidBridge.getDiscordVersionName(context) ?: "Unknown" }
    val ignoringBattery = remember {
        context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) ?: false
    }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}

    DarkGreyCard {
        Text("Health Check & Account Compatibility", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        RowItem("Discord app (com.discord)", if (discordInstalled) "Installed ($discordVer)" else "Missing", discordInstalled)
        RowItem("Discord Social SDK AAR", if (DiscordSdkAndroidBridge.isSdkBundled) "Bundled" else "Missing (Fake Mode)", DiscordSdkAndroidBridge.isSdkBundled)
        RowItem("SDK Activity Attached", if (DiscordSdkAndroidBridge.isActivityAttached) "Yes" else "No", DiscordSdkAndroidBridge.isActivityAttached)
        RowItem("Application ID", if (appId > 0L) "$appId" else "Not set", appId > 0L)
        RowItem("Keeper Status", "${keeper.status.name} · ${keeper.activeTitle}", keeper.status == KeeperPublishStatus.LIVE)
        RowItem("Battery optimization", if (ignoringBattery) "Unrestricted" else "Optimized", ignoringBattery)

        lastError?.let {
            Spacer(Modifier.height(4.dp))
            Text("Last error: $it", color = ErrorRed, style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "If one Discord account works and another does not:\n" +
                "1. Open Discord -> Settings -> Activity Privacy -> enable \"Share my activity\".\n" +
                "2. Make sure your Discord status is Online/Idle/DND (Invisible hides Rich Presence).\n" +
                "3. Ensure the Discord Android app is updated and signed into the target account.\n" +
                "4. Buttons only appear to OTHER users — verify with a second account.",
            style = MaterialTheme.typography.bodySmall,
            color = MutedGrey
        )
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text("Restore last presence on boot", style = MaterialTheme.typography.bodyMedium)
            Switch(checked = restoreOnBoot, onCheckedChange = onToggleRestoreOnBoot)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                OutlinedButton(onClick = { notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS) }) { Text("Notifs") }
            }
            OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }) { Text("Battery") }
            OutlinedButton(onClick = {
                PresetTransfer.shareText(context, "Diagnostics", DiagnosticsLogger.exportText().ifBlank { "No logs." })
            }) { Text("Logs") }
        }
    }
}

@Composable
private fun RowItem(label: String, value: String, ok: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MutedGrey)
        Text(value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.SemiBold, color = if (ok) SuccessGreen else ErrorRed)
    }
}
