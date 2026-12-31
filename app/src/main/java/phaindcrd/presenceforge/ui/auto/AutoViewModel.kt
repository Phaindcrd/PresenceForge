package phaindcrd.presenceforge.ui.auto

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import phaindcrd.presenceforge.data.db.*
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.service.*
import javax.inject.Inject

@HiltViewModel
class AutoViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ruleDao: AutomationRuleDao,
    presetDao: PresetDao,
    private val coordinator: AutomationCoordinator,
    private val deviceContext: DeviceContextProvider
) : ViewModel() {
    val config: StateFlow<AutomationConfig> = coordinator.config
    val activeSummary: StateFlow<String> = coordinator.activeSummary
    val decision: StateFlow<AutoEvaluationDecision> = coordinator.decision
    val manualOverride: StateFlow<ManualOverrideState> = coordinator.manualOverride
    val executionHistory: StateFlow<List<SchedulerExecutionRecord>> = coordinator.executionHistory
    val rules: StateFlow<List<AutomationRuleEntity>> = ruleDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val presets: StateFlow<List<PresetEntity>> = presetDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _liveVars = MutableStateFlow("")
    val liveVars: StateFlow<String> = _liveVars.asStateFlow()

    private val _ruleMessage = MutableStateFlow<String?>(null)
    val ruleMessage: StateFlow<String?> = _ruleMessage.asStateFlow()

    init {
        refreshVariables()
    }

    fun setAutomationEnabled(e: Boolean) = coordinator.updateConfig { it.copy(enabled = e) }
    fun setNowPlayingEnabled(e: Boolean) = coordinator.updateConfig { it.copy(nowPlayingEnabled = e) }
    fun setNowPlayingDefaultImage(v: String) = coordinator.updateConfig { it.copy(nowPlayingDefaultImage = v) }
    fun setRotationInterval(s: Long) = coordinator.updateConfig { it.copy(rotationIntervalSec = s) }
    fun setFallbackPolicy(policy: FallbackPolicy) = coordinator.updateConfig { it.copy(fallbackPolicy = policy) }
    fun setFallbackPreset(presetId: Long) = coordinator.updateConfig { it.copy(fallbackPresetId = presetId) }
    fun togglePresetInRotation(id: Long) = coordinator.updateConfig { c -> c.copy(rotationPresetIds = if (id in c.rotationPresetIds) c.rotationPresetIds - id else c.rotationPresetIds + id) }
    fun resumeAutomation() = coordinator.resumeFromManualOverride()
    fun clearExecutionHistory() = coordinator.clearExecutionHistory()
    fun clearRuleMessage() { _ruleMessage.value = null }

    fun saveRule(
        existingId: Long = 0L,
        title: String,
        trigger: TriggerType,
        rawParam: String,
        presetId: Long,
        priority: Int,
        enabled: Boolean = true
    ): Boolean {
        val cleanParam = if (trigger == TriggerType.TIME_SCHEDULE || trigger == TriggerType.FOREGROUND_APP) {
            rawParam.trim()
        } else {
            ""
        }
        val fallbackTitle = context.getString(phaindcrd.presenceforge.ui.theme.UiLabelLocalizer.triggerTypeRes(trigger))
        val candidate = AutomationRuleEntity(
            id = existingId,
            title = title.trim().ifEmpty { fallbackTitle }.take(64),
            triggerType = trigger.name,
            triggerParam = cleanParam,
            presetId = presetId,
            priority = priority.coerceIn(-100, 1000),
            enabled = enabled
        )
        val issue = AutoPresenceRuleEngine.validateRule(candidate, presets.value.map { it.id }.toSet())
        if (issue != null) {
            _ruleMessage.value = issue.message
            return false
        }
        _ruleMessage.value = null
        viewModelScope.launch {
            ruleDao.upsert(candidate)
            if (coordinator.config.value.enabled) coordinator.evaluateOnce()
        }
        return true
    }

    fun toggleRule(id: Long, e: Boolean) = viewModelScope.launch {
        ruleDao.setEnabled(id, e)
        if (coordinator.config.value.enabled) coordinator.evaluateOnce()
    }

    fun deleteRule(id: Long) = viewModelScope.launch {
        ruleDao.deleteById(id)
        if (coordinator.config.value.enabled) coordinator.evaluateOnce()
    }

    fun runNow() = viewModelScope.launch(Dispatchers.IO) { coordinator.evaluateOnce() }
    fun hasUsageAccess(): Boolean = deviceContext.hasUsageStatsPermission()
    fun hasMediaAccess(): Boolean = MediaMonitorService.isNotificationAccessGranted(context)

    fun refreshVariables() = viewModelScope.launch {
        val text = withContext(Dispatchers.IO) {
            val b = deviceContext.getBattery()
            val m = MediaMonitorService.refreshSessions(context)
            val ctx = VariableContext(
                batteryPct = b.percent,
                isCharging = b.isCharging,
                foregroundApp = deviceContext.getAppLabel(deviceContext.getForegroundAppPackage()),
                track = m?.title.orEmpty(),
                artist = m?.artist.orEmpty()
            )
            TemplateEngine.resolveText("{time} · {date} · {battery} ({charging}) · {app} · {track} - {artist}", ctx)
        }
        _liveVars.value = text
    }
}
