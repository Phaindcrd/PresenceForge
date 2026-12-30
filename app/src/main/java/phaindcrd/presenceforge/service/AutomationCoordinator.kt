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
import phaindcrd.presenceforge.data.prefs.AppPreferences
import phaindcrd.presenceforge.data.prefs.PersistedAutomationPrefs
import phaindcrd.presenceforge.domain.*
import java.util.Calendar
import javax.inject.Inject
import javax.inject.Singleton

data class AutomationConfig(
    val enabled: Boolean = false,
    val nowPlayingEnabled: Boolean = false,
    val nowPlayingDefaultImage: String = "",
    val rotationPresetIds: List<Long> = emptyList(),
    val rotationIntervalSec: Long = 60L,
    val fallbackPolicy: FallbackPolicy = FallbackPolicy.KEEP_CURRENT,
    val fallbackPresetId: Long = 0L
) {
    fun toEngineSettings(): AutoEngineSettings = AutoEngineSettings(
        enabled = enabled,
        nowPlayingEnabled = nowPlayingEnabled,
        nowPlayingDefaultImage = nowPlayingDefaultImage,
        rotationPresetIds = rotationPresetIds,
        fallbackPolicy = fallbackPolicy,
        fallbackPresetId = fallbackPresetId
    )

    fun toPersisted(): PersistedAutomationPrefs = PersistedAutomationPrefs(
        enabled = enabled,
        nowPlayingEnabled = nowPlayingEnabled,
        nowPlayingDefaultImage = nowPlayingDefaultImage,
        rotationPresetIds = rotationPresetIds,
        rotationIntervalSec = rotationIntervalSec,
        fallbackPolicyKey = fallbackPolicy.name,
        fallbackPresetId = fallbackPresetId
    )

    companion object {
        fun fromPersisted(p: PersistedAutomationPrefs): AutomationConfig = AutomationConfig(
            enabled = p.enabled,
            nowPlayingEnabled = p.nowPlayingEnabled,
            nowPlayingDefaultImage = p.nowPlayingDefaultImage,
            rotationPresetIds = p.rotationPresetIds,
            rotationIntervalSec = p.rotationIntervalSec.coerceAtLeast(AutomationCoordinator.MIN_ROTATION_SEC),
            fallbackPolicy = FallbackPolicy.fromKey(p.fallbackPolicyKey),
            fallbackPresetId = p.fallbackPresetId
        )
    }
}

@Singleton
class AutomationCoordinator @Inject constructor(
    @ApplicationContext private val context: Context,
    private val ruleDao: AutomationRuleDao,
    private val presetDao: PresetDao,
    private val appPreferences: AppPreferences,
    private val deviceContext: DeviceContextProvider,
    private val json: Json
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var loopJob: Job? = null

    @Volatile private var rotationIdx = 0
    @Volatile private var lastAppliedPayloadSig: String? = null

    private val _config = MutableStateFlow(AutomationConfig())
    val config: StateFlow<AutomationConfig> = _config.asStateFlow()

    private val _manualOverride = MutableStateFlow(ManualOverrideState())
    val manualOverride: StateFlow<ManualOverrideState> = _manualOverride.asStateFlow()

    private val _decision = MutableStateFlow(
        AutoEvaluationDecision(status = AutoEngineStatus.DISABLED, summary = "Automation disabled")
    )
    val decision: StateFlow<AutoEvaluationDecision> = _decision.asStateFlow()

    private val _activeSummary = MutableStateFlow("Automation disabled")
    val activeSummary: StateFlow<String> = _activeSummary.asStateFlow()

    private val _executionHistory = MutableStateFlow<List<SchedulerExecutionRecord>>(emptyList())
    val executionHistory: StateFlow<List<SchedulerExecutionRecord>> = _executionHistory.asStateFlow()

    init {
        scope.launch {
            appPreferences.prefs
                .collect { userPrefs ->
                    val decodedHist = SchedulerExecutionHistoryCodec.decode(userPrefs.schedulerHistoryJson)
                    if (decodedHist != _executionHistory.value && _executionHistory.value.isEmpty()) {
                        _executionHistory.value = decodedHist
                    }
                    val restored = AutomationConfig.fromPersisted(userPrefs.automation)
                    val prev = _config.value
                    if (restored != prev) {
                        _config.value = restored
                        if (restored.enabled && loopJob?.isActive != true) {
                            ensureLoopRunning()
                        } else if (!restored.enabled && prev.enabled) {
                            loopJob?.cancel()
                            loopJob = null
                            lastAppliedPayloadSig = null
                            _manualOverride.value = ManualOverrideState()
                            _decision.value = AutoEvaluationDecision(status = AutoEngineStatus.DISABLED, summary = "Automation disabled")
                            _activeSummary.value = "Automation disabled"
                            phaindcrd.presenceforge.worker.PresenceScheduleWorker.cancel(context)
                        }
                    }
                }
        }
    }

    private fun recordExecution(
        outcome: SchedulerExecutionOutcome,
        reason: String,
        ruleId: Long? = null,
        ruleTitle: String = "",
        nowMs: Long = System.currentTimeMillis()
    ) {
        val (updated, encoded) = SchedulerExecutionHistoryCodec.appendAndEncode(
            current = _executionHistory.value,
            next = SchedulerExecutionRecord(
                timestampMs = nowMs,
                ruleId = ruleId,
                ruleTitle = ruleTitle,
                outcome = outcome,
                reason = reason
            )
        )
        _executionHistory.value = updated
        scope.launch {
            runCatching { appPreferences.setSchedulerHistoryJson(encoded) }
        }
    }

    fun clearExecutionHistory() {
        _executionHistory.value = emptyList()
        scope.launch { runCatching { appPreferences.setSchedulerHistoryJson("") } }
    }

    fun updateConfig(transform: (AutomationConfig) -> AutomationConfig) {
        val prev = _config.value
        val next = transform(prev).let {
            it.copy(rotationIntervalSec = it.rotationIntervalSec.coerceIn(MIN_ROTATION_SEC, 600L))
        }
        _config.value = next
        scope.launch {
            runCatching { appPreferences.setAutomationPrefs(next.toPersisted()) }
        }
        if (next.enabled) {
            if (!prev.enabled) {
                lastAppliedPayloadSig = null
                _manualOverride.value = ManualOverrideState()
            }
            if (!prev.enabled || loopJob?.isActive != true) {
                ensureLoopRunning()
            }
        } else {
            loopJob?.cancel()
            loopJob = null
            lastAppliedPayloadSig = null
            _manualOverride.value = ManualOverrideState()
            _decision.value = AutoEvaluationDecision(status = AutoEngineStatus.DISABLED, summary = "Automation disabled")
            _activeSummary.value = "Automation disabled"
            phaindcrd.presenceforge.worker.PresenceScheduleWorker.cancel(context)
            DiagnosticsLogger.info("AUTO", "Automation stopped", code = "AUTO_DISABLED")
        }
    }

    fun activateManualOverride(reason: String = "Manual apply", durationMs: Long? = null) {
        val now = System.currentTimeMillis()
        val next = ManualOverrideState(
            active = true,
            setAtMs = now,
            untilEpochMs = durationMs?.let { now + it.coerceAtLeast(60_000L) },
            reason = reason.trim().take(80)
        )
        _manualOverride.value = next
        if (_config.value.enabled) {
            val msg = "Paused by manual override (${next.reason.ifBlank { "Manual apply" }})"
            _activeSummary.value = msg
            _decision.value = _decision.value.copy(
                status = AutoEngineStatus.PAUSED_MANUAL_OVERRIDE,
                action = AutoActionKind.NONE,
                shouldApply = false,
                reasonCode = "MANUAL_OVERRIDE_ACTIVE",
                summary = msg
            )
            DiagnosticsLogger.info("AUTO", msg, code = "AUTO_OVERRIDE_ON")
        }
    }

    fun resumeFromManualOverride() {
        _manualOverride.value = ManualOverrideState()
        lastAppliedPayloadSig = null
        DiagnosticsLogger.info("AUTO", "Resumed automation from manual override", code = "AUTO_OVERRIDE_OFF")
        if (_config.value.enabled) {
            scope.launch {
                runCatching { evaluateOnce() }
            }
        }
    }

    private fun ensureLoopRunning() {
        loopJob?.cancel()
        loopJob = scope.launch {
            while (isActive && _config.value.enabled) {
                try {
                    evaluateOnce()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    DiagnosticsLogger.error("AUTO", "Evaluation error: ${t.message ?: t.javaClass.simpleName}", code = "AUTO_EVAL_ERR")
                    _activeSummary.value = "Automation error: ${t.message ?: "unexpected error"}"
                }
                delay(_config.value.rotationIntervalSec.coerceAtLeast(MIN_ROTATION_SEC) * 1000L)
            }
        }
    }

    suspend fun evaluateOnce(): AutoEvaluationDecision = withContext(Dispatchers.IO) {
        val cfg = _config.value
        val nowMs = System.currentTimeMillis()
        val override = _manualOverride.value
        if (override.active && !override.isEffective(nowMs)) {
            _manualOverride.value = ManualOverrideState()
        }

        val bat = deviceContext.getBattery()
        val audio = deviceContext.isExternalAudioConnected()

        val hasUsage = deviceContext.hasUsageStatsPermission()
        val fgPair: Pair<TriggerReadState, String?> = if (!hasUsage) {
            TriggerReadState.PERMISSION_MISSING to null
        } else {
            val pkg = deviceContext.getForegroundAppPackage()
            if (pkg.isNullOrBlank()) TriggerReadState.UNAVAILABLE to null
            else TriggerReadState.AVAILABLE to pkg
        }

        val hasMediaAccess = MediaMonitorService.isNotificationAccessGranted(context)
        val mediaPair: Pair<TriggerReadState, NowPlayingInfo?> = if (!hasMediaAccess) {
            TriggerReadState.PERMISSION_MISSING to null
        } else {
            val media = MediaMonitorService.refreshSessions(context)
            TriggerReadState.AVAILABLE to media
        }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val minuteOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val snapshot = TriggerSnapshot(
            batteryPct = bat.percent,
            isCharging = bat.isCharging,
            externalAudioConnected = audio,
            foregroundAppState = fgPair.first,
            foregroundAppPackage = fgPair.second,
            foregroundAppLabel = deviceContext.getAppLabel(fgPair.second),
            mediaState = mediaPair.first,
            mediaInfo = mediaPair.second,
            currentMinuteOfDay = minuteOfDay,
            currentDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        )

        val allRules = ruleDao.observeAll().first()
        val allPresets = presetDao.observeAll().first()
        if (cfg.enabled) {
            phaindcrd.presenceforge.worker.PresenceScheduleWorker.scheduleNextWakeup(context, allRules, nowMs)
        } else {
            phaindcrd.presenceforge.worker.PresenceScheduleWorker.cancel(context)
        }
        val result = AutoPresenceRuleEngine.evaluate(
            settings = cfg.toEngineSettings(),
            rules = allRules,
            presets = allPresets,
            snapshot = snapshot,
            manualOverride = _manualOverride.value,
            lastAppliedSignature = lastAppliedPayloadSig,
            rotationIndex = rotationIdx,
            nowMs = nowMs,
            isPackageInstalled = deviceContext::isPackageInstalled
        )
        rotationIdx = result.nextRotationIndex
        _decision.value = result

        if (!result.shouldApply) {
            _activeSummary.value = result.summary
            if (result.status == AutoEngineStatus.PAUSED_MANUAL_OVERRIDE || result.status == AutoEngineStatus.INVALID_RULES_ONLY) {
                val last = _executionHistory.value.lastOrNull()
                if (last?.reason != result.summary) {
                    recordExecution(
                        outcome = if (result.status == AutoEngineStatus.INVALID_RULES_ONLY) SchedulerExecutionOutcome.FAILED else SchedulerExecutionOutcome.SKIPPED,
                        reason = result.summary,
                        ruleId = result.winningRuleId,
                        ruleTitle = result.winningRuleTitle.orEmpty(),
                        nowMs = nowMs
                    )
                }
            }
            return@withContext result
        }

        when (result.action) {
            AutoActionKind.PUBLISH_ACTIVITY -> {
                val target = result.targetActivity ?: return@withContext result
                val source = ActivePresenceStateResolver.fromAutomationDecision(result)
                val started = PresenceKeeperService.startPublish(
                    context,
                    json.encodeToString(target),
                    force = false,
                    publishedSourceJson = json.encodeToString(source)
                )
                if (started) {
                    lastAppliedPayloadSig = result.payloadSignature
                    _activeSummary.value = result.summary
                    recordExecution(
                        outcome = SchedulerExecutionOutcome.UNVERIFIED,
                        reason = "${result.summary} (dispatched to SDK; Discord display unverified)",
                        ruleId = result.winningRuleId,
                        ruleTitle = result.winningRuleTitle ?: result.winningPresetTitle.orEmpty(),
                        nowMs = nowMs
                    )
                    DiagnosticsLogger.info("AUTO", "${result.summary} [${result.reasonCode}]", code = result.reasonCode)
                } else {
                    val blockedMsg = "${result.summary} (blocked in background — open app once)"
                    _activeSummary.value = blockedMsg
                    recordExecution(
                        outcome = SchedulerExecutionOutcome.FAILED,
                        reason = blockedMsg,
                        ruleId = result.winningRuleId,
                        ruleTitle = result.winningRuleTitle ?: result.winningPresetTitle.orEmpty(),
                        nowMs = nowMs
                    )
                    DiagnosticsLogger.warn("AUTO", blockedMsg, code = "AUTO_FGS_BLOCKED")
                }
            }
            AutoActionKind.CLEAR_PRESENCE -> {
                if (PresenceKeeperService.snapshot.value.running) {
                    PresenceKeeperService.sendAction(context, PresenceKeeperService.ACTION_CLEAR)
                }
                lastAppliedPayloadSig = AutoPresenceRuleEngine.CLEARED_SIGNATURE
                _activeSummary.value = result.summary
                recordExecution(
                    outcome = SchedulerExecutionOutcome.SUCCEEDED,
                    reason = result.summary,
                    nowMs = nowMs
                )
                DiagnosticsLogger.info("AUTO", result.summary, code = result.reasonCode)
            }
            AutoActionKind.NONE -> {
                _activeSummary.value = result.summary
            }
        }
        result
    }

    companion object { const val MIN_ROTATION_SEC = 20L }
}
