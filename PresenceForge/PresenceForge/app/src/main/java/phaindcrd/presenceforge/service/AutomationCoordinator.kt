package phaindcrd.presenceforge.service

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.data.db.*
import phaindcrd.presenceforge.domain.TemplateEngine
import phaindcrd.presenceforge.domain.VariableContext
import phaindcrd.presenceforge.engine.ActivityModel
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

data class AutomationConfig(
    val enabled: Boolean = false,
    val nowPlayingEnabled: Boolean = false,
    val nowPlayingDefaultImage: String = "",
    val rotationPresetIds: List<Long> = emptyList(),
    val rotationIntervalSec: Long = 60L
)

@Singleton
class AutomationCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ruleDao: AutomationRuleDao,
    private val presetDao: PresetDao,
    private val deviceContext: DeviceContextProvider,
    private val json: Json
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null
    private var rotationIdx = 0

    private val _config = MutableStateFlow(AutomationConfig())
    val config: StateFlow<AutomationConfig> = _config.asStateFlow()

    private val _activeSummary = MutableStateFlow("Automations off")
    val activeSummary: StateFlow<String> = _activeSummary.asStateFlow()

    fun updateConfig(transform: (AutomationConfig) -> AutomationConfig) {
        val next = transform(_config.value).let { it.copy(rotationIntervalSec = it.rotationIntervalSec.coerceAtLeast(MIN_ROTATION_SEC)) }
        _config.value = next
        if (next.enabled) {
            loopJob?.cancel()
            loopJob = scope.launch {
                while (isActive && _config.value.enabled) {
                    evaluateOnce()
                    delay(_config.value.rotationIntervalSec.coerceAtLeast(MIN_ROTATION_SEC) * 1000L)
                }
            }
        } else {
            loopJob?.cancel(); loopJob = null; _activeSummary.value = "Automations off"
        }
    }

    suspend fun evaluateOnce() {
        val cfg = _config.value
        val bat = deviceContext.getBattery()
        val fgPkg = deviceContext.getForegroundAppPackage()
        val audio = deviceContext.isExternalAudioConnected()
        val media = MediaMonitorService.refreshSessions(context)
        val varCtx = VariableContext(bat.percent, bat.isCharging, deviceContext.getAppLabel(fgPkg), media?.title.orEmpty(), media?.artist.orEmpty())

        val matched = ruleDao.observeAll().first().filter { it.enabled }.firstOrNull { matches(it, bat.isCharging, audio, fgPkg, media?.isPlaying == true) }
        if (matched != null) {
            val preset = presetDao.getById(matched.presetId)
            val act = preset?.let { runCatching { json.decodeFromString<ActivityModel>(it.activityJson) }.getOrNull() }
            if (act != null) {
                PresenceKeeperService.startPublish(context, json.encodeToString(TemplateEngine.resolveActivity(act, varCtx)))
                _activeSummary.value = "Rule: ${matched.title}"; return
            }
        }
        if (cfg.nowPlayingEnabled && media != null && media.isPlaying) {
            PresenceKeeperService.startPublish(context, json.encodeToString(media.toListeningActivity(cfg.nowPlayingDefaultImage)))
            _activeSummary.value = "Now Playing: ${media.title}"; return
        }
        if (cfg.rotationPresetIds.isNotEmpty()) {
            val preset = presetDao.getById(cfg.rotationPresetIds[rotationIdx++ % cfg.rotationPresetIds.size])
            val act = preset?.let { runCatching { json.decodeFromString<ActivityModel>(it.activityJson) }.getOrNull() }
            if (act != null) {
                PresenceKeeperService.startPublish(context, json.encodeToString(TemplateEngine.resolveActivity(act, varCtx)))
                _activeSummary.value = "Rotating: ${preset.title}"
            }
        }
    }

    private fun matches(r: AutomationRuleEntity, charging: Boolean, audio: Boolean, fgPkg: String?, media: Boolean): Boolean =
        when (runCatching { TriggerType.valueOf(r.triggerType) }.getOrNull()) {
            TriggerType.CHARGING -> charging
            TriggerType.AUDIO_OUTPUT -> audio
            TriggerType.FOREGROUND_APP -> !fgPkg.isNullOrBlank() && fgPkg.equals(r.triggerParam.trim(), true)
            TriggerType.MEDIA_PLAYING -> media
            TriggerType.TIME_SCHEDULE -> inRange(r.triggerParam)
            null -> false
        }

    private fun inRange(param: String): Boolean {
        val p = param.split("-"); if (p.size != 2) return false
        val s = hhmm(p[0]) ?: return false; val e = hhmm(p[1]) ?: return false
        val c = Calendar.getInstance(); val now = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE)
        return if (s <= e) now in s..e else (now >= s || now <= e)
    }

    private fun hhmm(v: String): Int? {
        val p = v.trim().split(":"); if (p.size != 2) return null
        val h = p[0].toIntOrNull() ?: return null; val m = p[1].toIntOrNull() ?: return null
        return if (h in 0..23 && m in 0..59) h * 60 + m else null
    }

    companion object { const val MIN_ROTATION_SEC = 20L }
}
