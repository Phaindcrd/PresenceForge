package phaindcrd.presenceforge.ui.auto

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import phaindcrd.presenceforge.data.db.*
import phaindcrd.presenceforge.domain.TemplateEngine
import phaindcrd.presenceforge.domain.VariableContext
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
    val rules: StateFlow<List<AutomationRuleEntity>> = ruleDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val presets: StateFlow<List<PresetEntity>> = presetDao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun setAutomationEnabled(e: Boolean) = coordinator.updateConfig { it.copy(enabled = e) }
    fun setNowPlayingEnabled(e: Boolean) = coordinator.updateConfig { it.copy(nowPlayingEnabled = e) }
    fun setNowPlayingDefaultImage(v: String) = coordinator.updateConfig { it.copy(nowPlayingDefaultImage = v) }
    fun setRotationInterval(s: Long) = coordinator.updateConfig { it.copy(rotationIntervalSec = s) }
    fun togglePresetInRotation(id: Long) = coordinator.updateConfig { c -> c.copy(rotationPresetIds = if (id in c.rotationPresetIds) c.rotationPresetIds - id else c.rotationPresetIds + id) }
    fun addRule(title: String, trigger: TriggerType, param: String, presetId: Long, prio: Int) = viewModelScope.launch {
        ruleDao.upsert(AutomationRuleEntity(title = title.trim().ifEmpty { trigger.label }, triggerType = trigger.name, triggerParam = param.trim(), presetId = presetId, priority = prio))
    }
    fun toggleRule(id: Long, e: Boolean) = viewModelScope.launch { ruleDao.setEnabled(id, e) }
    fun deleteRule(id: Long) = viewModelScope.launch { ruleDao.deleteById(id) }
    fun runNow() = viewModelScope.launch { coordinator.evaluateOnce() }
    fun hasUsageAccess() = deviceContext.hasUsageStatsPermission()
    fun hasMediaAccess() = MediaMonitorService.isNotificationAccessGranted(context)
    fun previewVariables(): String {
        val b = deviceContext.getBattery(); val m = MediaMonitorService.refreshSessions(context)
        val ctx = VariableContext(b.percent, b.isCharging, deviceContext.getAppLabel(deviceContext.getForegroundAppPackage()), m?.title.orEmpty(), m?.artist.orEmpty())
        return TemplateEngine.resolveText("{time} · {date} · {battery} ({charging}) · {app} · {track} - {artist}", ctx)
    }
}
