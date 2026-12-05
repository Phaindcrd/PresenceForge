package phaindcrd.presenceforge

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.data.prefs.UserPrefs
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

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var appPreferences: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DiscordSdkAndroidBridge.attachActivity(this)

        setContent {
            val prefs by appPreferences.prefs.collectAsStateWithLifecycle(initialValue = UserPrefs())
            LaunchedEffect(prefs.refreshRateHz) {
                DisplayRefreshHelper.applyRefreshRate(this@MainActivity, prefs.refreshRateHz)
            }
            PresenceForgeTheme(
                themeMode = ThemeMode.fromKey(prefs.themeModeKey),
                colorTheme = AppColorTheme.fromKey(prefs.colorThemeKey),
                fontFamily = AppFontFamily.fromKey(prefs.fontFamilyKey),
                uiScalePct = prefs.customization.clampedUiScalePct,
                cornerRadiusDp = prefs.customization.clampedCornerDp
            ) {
                PresenceForgeNavHost()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        DiscordSdkAndroidBridge.attachActivity(this)
        val snap = PresenceKeeperService.snapshot.value
        if (snap.running && !snap.paused && snap.status != KeeperPublishStatus.LIVE) {
            PresenceKeeperService.sendAction(this, PresenceKeeperService.ACTION_FOREGROUND_SYNC)
        }
    }
}
