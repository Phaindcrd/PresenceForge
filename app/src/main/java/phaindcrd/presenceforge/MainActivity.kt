package phaindcrd.presenceforge

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.data.prefs.CustomizationPrefs
import phaindcrd.presenceforge.domain.DiscordOAuthManager
import phaindcrd.presenceforge.domain.DiscordOAuthProtocol
import phaindcrd.presenceforge.engine.DiscordSdkAndroidBridge
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.service.PresenceKeeperService
import phaindcrd.presenceforge.ui.PresenceForgeNavHost
import phaindcrd.presenceforge.ui.components.PresenceStartingScreen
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
    val fontFamilyKey: String = AppFontFamily.NUNITO.name,
    val refreshRateHz: Int = 0,
    val uiScalePct: Int = CustomizationPrefs.DEFAULT_UI_SCALE_PCT,
    val cornerRadiusDp: Int = CustomizationPrefs.DEFAULT_CORNER_DP
)

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject lateinit var appPreferences: AppPreferences
    @Inject lateinit var discordOAuthManager: DiscordOAuthManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        DiscordSdkAndroidBridge.attachActivity(this)
        handleOAuthIntentIfPresent(intent)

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

            var showStartingScreen by rememberSaveable { mutableStateOf(true) }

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
                Box(modifier = Modifier.fillMaxSize()) {
                    PresenceForgeNavHost()
                    if (showStartingScreen) {
                        PresenceStartingScreen(onFinished = { showStartingScreen = false })
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleOAuthIntentIfPresent(intent)
    }

    private fun handleOAuthIntentIfPresent(intent: Intent?) {
        if (intent == null) return
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return
        val data = intent.data ?: return
        if (data.scheme.equals(DiscordOAuthProtocol.REDIRECT_SCHEME, ignoreCase = true) &&
            data.host.equals(DiscordOAuthProtocol.REDIRECT_HOST, ignoreCase = true) &&
            data.path == DiscordOAuthProtocol.REDIRECT_PATH
        ) {
            intent.data = null
            lifecycleScope.launch {
                discordOAuthManager.handleRedirectUri(data).onSuccess {
                    val snap = PresenceKeeperService.snapshot.value
                    if (snap.running && !snap.paused) {
                        PresenceKeeperService.sendAction(
                            this@MainActivity,
                            PresenceKeeperService.ACTION_FOREGROUND_SYNC
                        )
                    }
                }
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
