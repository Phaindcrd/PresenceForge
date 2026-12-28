package phaindcrd.presenceforge

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.data.prefs.CustomizationPrefs
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.PresenceKeeperService
import phaindcrd.presenceforge.ui.PresenceForgeNavHost
import phaindcrd.presenceforge.ui.theme.AppColorTheme
import phaindcrd.presenceforge.ui.theme.AppFontFamily
import phaindcrd.presenceforge.ui.theme.PresenceForgeTheme
import phaindcrd.presenceforge.ui.theme.ThemeMode
import phaindcrd.presenceforge.ui.util.DisplayRefreshHelper
import javax.inject.Inject

@Immutable
private data class RootThemeState(
    val themeModeKey: String = ThemeMode.SYSTEM.name,
    val colorThemeKey: String = AppColorTheme.AMOLED_BLACK.name,
    val fontFamilyKey: String = AppFontFamily.INTER.name,
    val refreshRateHz: Int = 0,
    val uiScalePct: Int = CustomizationPrefs.DEFAULT_UI_SCALE_PCT,
    val cornerRadiusDp: Int = CustomizationPrefs.DEFAULT_CORNER_DP
)

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var appPreferences: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DiscordSdkAndroidBridge.attachActivity(this)

        setContent {
            val rootTheme by remember(appPreferences) {
                appPreferences.prefs
                    .map { p ->
                        RootThemeState(
                            themeModeKey = p.themeModeKey,
                            colorThemeKey = p.colorThemeKey,
                            fontFamilyKey = p.fontFamilyKey,
                            refreshRateHz = p.refreshRateHz,
                            uiScalePct = p.customization.clampedUiScalePct,
                            cornerRadiusDp = p.customization.clampedCornerDp
                        )
                    }
                    .distinctUntilChanged()
            }.collectAsStateWithLifecycle(initialValue = RootThemeState())

            LaunchedEffect(rootTheme.refreshRateHz) {
                DisplayRefreshHelper.applyRefreshRate(this@MainActivity, rootTheme.refreshRateHz)
            }
            PresenceForgeTheme(
                themeMode = ThemeMode.fromKey(rootTheme.themeModeKey),
                colorTheme = AppColorTheme.fromKey(rootTheme.colorThemeKey),
                fontFamily = AppFontFamily.fromKey(rootTheme.fontFamilyKey),
                uiScalePct = rootTheme.uiScalePct,
                cornerRadiusDp = rootTheme.cornerRadiusDp
            ) {
                PresenceForgeNavHost()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        DiscordSdkAndroidBridge.attachActivity(this)
        val snap = PresenceKeeperService.snapshot.value
        if (snap.running && !snap.paused) {
            if (snap.status == KeeperPublishStatus.LIVE && !snap.isSimulatedMode) {
                PresenceKeeperService.sendAction(this, PresenceKeeperService.ACTION_REFRESH_ACCOUNT_IF_STALE)
            } else if (snap.status != KeeperPublishStatus.LIVE) {
                PresenceKeeperService.sendAction(this, PresenceKeeperService.ACTION_FOREGROUND_SYNC)
            }
        }
    }
}
