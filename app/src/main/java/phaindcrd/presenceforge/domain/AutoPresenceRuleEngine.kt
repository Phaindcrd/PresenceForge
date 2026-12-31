package phaindcrd.presenceforge.domain

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.data.db.AutomationRuleEntity
import phaindcrd.presenceforge.data.db.PresetEntity
import phaindcrd.presenceforge.data.db.TriggerType
import phaindcrd.presenceforge.engine.ActivityModel
import phaindcrd.presenceforge.service.NowPlayingInfo
import java.util.TimeZone

enum class TriggerReadState {
    AVAILABLE,
    PERMISSION_MISSING,
    UNAVAILABLE,
    ERROR
}

enum class FallbackPolicy {
    KEEP_CURRENT,
    APPLY_DEFAULT_PRESET,
    CLEAR_PRESENCE;

    companion object {
        fun fromKey(raw: String?): FallbackPolicy =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: KEEP_CURRENT
    }
}

data class ManualOverrideState(
    val active: Boolean = false,
    val setAtMs: Long = 0L,
    val untilEpochMs: Long? = null,
    val reason: String = ""
) {
    fun isEffective(nowMs: Long): Boolean =
        active && (untilEpochMs == null || nowMs < untilEpochMs)
}

data class TriggerSnapshot(
    val batteryPct: Int = 100,
    val isCharging: Boolean = false,
    val externalAudioConnected: Boolean = false,
    val foregroundAppState: TriggerReadState = TriggerReadState.UNAVAILABLE,
    val foregroundAppPackage: String? = null,
    val foregroundAppLabel: String = "",
    val mediaState: TriggerReadState = TriggerReadState.UNAVAILABLE,
    val mediaInfo: NowPlayingInfo? = null,
    val currentMinuteOfDay: Int = 0,
    val currentDayOfWeek: Int? = null
)

enum class AutoEngineStatus {
    DISABLED,
    PAUSED_MANUAL_OVERRIDE,
    ACTIVE_RULE,
    ACTIVE_NOW_PLAYING,
    ACTIVE_ROTATION,
    FALLBACK_APPLIED,
    FALLBACK_CLEARED,
    WAITING_FOR_DATA,
    MISSING_PERMISSION,
    NO_MATCH_KEPT,
    INVALID_RULES_ONLY
}

enum class AutoActionKind {
    NONE,
    PUBLISH_ACTIVITY,
    CLEAR_PRESENCE
}

data class RuleValidationIssue(
    val code: String,
    val message: String
)

data class RuleDiagnostic(
    val ruleId: Long,
    val title: String,
    val valid: Boolean,
    val matched: Boolean,
    val reasonCode: String,
    val detail: String
)

data class AutoEngineSettings(
    val enabled: Boolean = false,
    val nowPlayingEnabled: Boolean = false,
    val nowPlayingDefaultImage: String = "",
    val rotationPresetIds: List<Long> = emptyList(),
    val fallbackPolicy: FallbackPolicy = FallbackPolicy.KEEP_CURRENT,
    val fallbackPresetId: Long = 0L
)

data class AutoEvaluationDecision(
    val status: AutoEngineStatus,
    val action: AutoActionKind = AutoActionKind.NONE,
    val targetActivity: ActivityModel? = null,
    val payloadSignature: String? = null,
    val shouldApply: Boolean = false,
    val winningRuleId: Long? = null,
    val winningRuleTitle: String? = null,
    val winningPresetId: Long? = null,
    val winningPresetTitle: String? = null,
    val reasonCode: String = "",
    val summary: String = "",
    val ruleDiagnostics: List<RuleDiagnostic> = emptyList(),
    val nextRotationIndex: Int = 0
)

/**
 * Pure, deterministic, Compose-free Auto Presence Rules engine.
 * - Tie-breaker: higher [AutomationRuleEntity.priority] wins; equal priority breaks by lower [AutomationRuleEntity.id].
 * - Never clears or overwrites presence when triggers fail to read or permissions are revoked.
 * - Deduplicates identical resolved payloads via [payloadSignature] so unchanged presence is never spammed.
 */
object AutoPresenceRuleEngine {
    const val CLEARED_SIGNATURE = "__PRESENCE_CLEARED__"
    private val packageRegex = Regex("""^[a-zA-Z][a-zA-Z0-9_]*(\.[a-zA-Z0-9_]+)+$""")
    private val canonicalJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun validateRule(
        rule: AutomationRuleEntity,
        existingPresetIds: Set<Long>,
        isPackageInstalled: ((String) -> Boolean)? = null
    ): RuleValidationIssue? {
        val trigger = runCatching { TriggerType.valueOf(rule.triggerType) }.getOrNull()
            ?: return RuleValidationIssue("UNKNOWN_TRIGGER", "Unsupported trigger type: ${rule.triggerType}")
        if (rule.presetId !in existingPresetIds) {
            return RuleValidationIssue("PRESET_MISSING", "Target preset no longer exists")
        }
        when (trigger) {
            TriggerType.TIME_SCHEDULE -> {
                if (PresenceScheduleSpec.parse(rule.triggerParam) == null) {
                    return RuleValidationIssue("INVALID_TIME_RANGE", "Time range must be HH:MM-HH:MM or MON,TUE@HH:MM-HH:MM")
                }
            }
            TriggerType.FOREGROUND_APP -> {
                val pkg = rule.triggerParam.trim()
                if (!packageRegex.matches(pkg)) {
                    return RuleValidationIssue("INVALID_PACKAGE", "Enter a valid Android package name (e.g. com.spotify.music)")
                }
                if (isPackageInstalled != null && !isPackageInstalled(pkg)) {
                    return RuleValidationIssue("PACKAGE_UNINSTALLED", "App \"$pkg\" is not installed")
                }
            }
            else -> Unit
        }
        return null
    }

    fun parseTimeRangeMinutes(param: String): Pair<Int, Int>? {
        val spec = PresenceScheduleSpec.parse(param) ?: return null
        return spec.startMinute to spec.endMinute
    }

    fun isMinuteInRange(minuteOfDay: Int, param: String): Boolean {
        val spec = PresenceScheduleSpec.parse(param) ?: return false
        val m = minuteOfDay.coerceIn(0, 1439)
        return if (!spec.crossesMidnight) m in spec.startMinute..spec.endMinute
        else (m >= spec.startMinute || m <= spec.endMinute)
    }

    fun isScheduleActive(
        param: String,
        minuteOfDay: Int,
        dayOfWeek: ScheduleDay
    ): Boolean {
        val spec = PresenceScheduleSpec.parse(param) ?: return false
        return spec.isActiveAt(dayOfWeek, minuteOfDay)
    }

    fun computePayloadSignature(activity: ActivityModel): String =
        canonicalJson.encodeToString(activity)

    fun evaluate(
        settings: AutoEngineSettings,
        rules: List<AutomationRuleEntity>,
        presets: List<PresetEntity>,
        snapshot: TriggerSnapshot,
        manualOverride: ManualOverrideState = ManualOverrideState(),
        lastAppliedSignature: String? = null,
        rotationIndex: Int = 0,
        nowMs: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
        isPackageInstalled: ((String) -> Boolean)? = null
    ): AutoEvaluationDecision {
        val presetsById = presets.associateBy { it.id }
        val sortedRules = rules.sortedWith(
            compareByDescending<AutomationRuleEntity> { it.priority }.thenBy { it.id }
        )

        val diagnostics = mutableListOf<RuleDiagnostic>()
        var anyEnabledRule = false
        var anyValidEnabledRule = false
        var missingPermission = false
        var waitingOrError = false
        var winningRule: AutomationRuleEntity? = null
        var winningActivity: ActivityModel? = null

        val varCtx = VariableContext(
            batteryPct = snapshot.batteryPct,
            isCharging = snapshot.isCharging,
            foregroundApp = snapshot.foregroundAppLabel,
            track = snapshot.mediaInfo?.title.orEmpty(),
            artist = snapshot.mediaInfo?.artist.orEmpty()
        )

        for (rule in sortedRules) {
            if (!rule.enabled) {
                diagnostics += RuleDiagnostic(rule.id, rule.title, valid = true, matched = false, reasonCode = "RULE_DISABLED", detail = "Disabled")
                continue
            }
            anyEnabledRule = true
            val issue = validateRule(rule, presetsById.keys, isPackageInstalled)
            if (issue != null) {
                diagnostics += RuleDiagnostic(rule.id, rule.title, valid = false, matched = false, reasonCode = issue.code, detail = issue.message)
                continue
            }
            val preset = presetsById[rule.presetId]!!
            val decoded = runCatching { canonicalJson.decodeFromString<ActivityModel>(preset.activityJson) }.getOrNull()
            if (decoded == null) {
                diagnostics += RuleDiagnostic(rule.id, rule.title, valid = false, matched = false, reasonCode = "PRESET_CORRUPT", detail = "Preset JSON invalid")
                continue
            }
            anyValidEnabledRule = true

            val trigger = TriggerType.valueOf(rule.triggerType)
            val effectiveDay = snapshot.currentDayOfWeek?.let(ScheduleDay::fromCalendarDay)
                ?: ScheduleDay.fromCalendarDay(
                    java.util.Calendar.getInstance(timeZone).apply { timeInMillis = nowMs }.get(java.util.Calendar.DAY_OF_WEEK)
                )
                ?: ScheduleDay.MON
            val (matched, reasonCode, detail) = evaluateTrigger(trigger, rule.triggerParam, snapshot, effectiveDay)
            if (reasonCode == "MISSING_USAGE_ACCESS" || reasonCode == "MISSING_MEDIA_ACCESS") {
                missingPermission = true
            } else if (reasonCode == "FOREGROUND_UNAVAILABLE" || reasonCode == "MEDIA_UNAVAILABLE") {
                waitingOrError = true
            }

            diagnostics += RuleDiagnostic(rule.id, rule.title, valid = true, matched = matched, reasonCode = reasonCode, detail = detail)
            if (matched && winningRule == null) {
                winningRule = rule
                winningActivity = TemplateEngine.resolveActivity(decoded, varCtx, nowMs, timeZone)
            }
        }

        if (!settings.enabled) {
            return AutoEvaluationDecision(
                status = AutoEngineStatus.DISABLED,
                action = AutoActionKind.NONE,
                shouldApply = false,
                reasonCode = "AUTO_DISABLED",
                summary = "Automation disabled",
                ruleDiagnostics = diagnostics,
                nextRotationIndex = rotationIndex
            )
        }

        if (manualOverride.isEffective(nowMs)) {
            return AutoEvaluationDecision(
                status = AutoEngineStatus.PAUSED_MANUAL_OVERRIDE,
                action = AutoActionKind.NONE,
                shouldApply = false,
                reasonCode = "MANUAL_OVERRIDE_ACTIVE",
                summary = "Paused by manual override${manualOverride.reason.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()}",
                ruleDiagnostics = diagnostics,
                nextRotationIndex = rotationIndex
            )
        }

        if (winningRule != null && winningActivity != null) {
            val sig = computePayloadSignature(winningActivity)
            val winningPreset = presetsById[winningRule.presetId]
            return AutoEvaluationDecision(
                status = AutoEngineStatus.ACTIVE_RULE,
                action = AutoActionKind.PUBLISH_ACTIVITY,
                targetActivity = winningActivity,
                payloadSignature = sig,
                shouldApply = sig != lastAppliedSignature,
                winningRuleId = winningRule.id,
                winningRuleTitle = winningRule.title,
                winningPresetId = winningPreset?.id ?: winningRule.presetId,
                winningPresetTitle = winningPreset?.title,
                reasonCode = "RULE_MATCHED_${winningRule.triggerType}",
                summary = "Active rule: ${winningRule.title} (P${winningRule.priority})",
                ruleDiagnostics = diagnostics,
                nextRotationIndex = rotationIndex
            )
        }

        // Now Playing trigger
        if (settings.nowPlayingEnabled) {
            when (snapshot.mediaState) {
                TriggerReadState.PERMISSION_MISSING -> missingPermission = true
                TriggerReadState.UNAVAILABLE, TriggerReadState.ERROR -> waitingOrError = true
                TriggerReadState.AVAILABLE -> {
                    val media = snapshot.mediaInfo
                    if (media != null && media.isPlaying) {
                        val act = media.toListeningActivity(settings.nowPlayingDefaultImage)
                        val sig = computePayloadSignature(act)
                        return AutoEvaluationDecision(
                            status = AutoEngineStatus.ACTIVE_NOW_PLAYING,
                            action = AutoActionKind.PUBLISH_ACTIVITY,
                            targetActivity = act,
                            payloadSignature = sig,
                            shouldApply = sig != lastAppliedSignature,
                            reasonCode = "NOW_PLAYING_ACTIVE",
                            summary = "Now Playing: ${media.title}",
                            ruleDiagnostics = diagnostics,
                            nextRotationIndex = rotationIndex
                        )
                    }
                }
            }
        }

        // Preset rotation
        val validRotationPresets = settings.rotationPresetIds.mapNotNull { id ->
            val p = presetsById[id] ?: return@mapNotNull null
            val act = runCatching { canonicalJson.decodeFromString<ActivityModel>(p.activityJson) }.getOrNull() ?: return@mapNotNull null
            p to act
        }
        if (validRotationPresets.isNotEmpty()) {
            val safeIdx = ((rotationIndex % validRotationPresets.size) + validRotationPresets.size) % validRotationPresets.size
            val (preset, rawAct) = validRotationPresets[safeIdx]
            val resolved = TemplateEngine.resolveActivity(rawAct, varCtx, nowMs, timeZone)
            val sig = computePayloadSignature(resolved)
            return AutoEvaluationDecision(
                status = AutoEngineStatus.ACTIVE_ROTATION,
                action = AutoActionKind.PUBLISH_ACTIVITY,
                targetActivity = resolved,
                payloadSignature = sig,
                shouldApply = sig != lastAppliedSignature,
                winningPresetId = preset.id,
                winningPresetTitle = preset.title,
                reasonCode = "ROTATION_ACTIVE",
                summary = "Rotating: ${preset.title}",
                ruleDiagnostics = diagnostics,
                nextRotationIndex = (safeIdx + 1) % validRotationPresets.size
            )
        }

        // No rule matched: never clear/overwrite when permission missing or trigger read failed
        if (missingPermission) {
            return AutoEvaluationDecision(
                status = AutoEngineStatus.MISSING_PERMISSION,
                action = AutoActionKind.NONE,
                shouldApply = false,
                reasonCode = "TRIGGER_PERMISSION_MISSING",
                summary = "Missing required permission for enabled trigger (current presence kept)",
                ruleDiagnostics = diagnostics,
                nextRotationIndex = rotationIndex
            )
        }
        if (waitingOrError) {
            return AutoEvaluationDecision(
                status = AutoEngineStatus.WAITING_FOR_DATA,
                action = AutoActionKind.NONE,
                shouldApply = false,
                reasonCode = "TRIGGER_DATA_UNAVAILABLE",
                summary = "Waiting for trigger data (current presence kept)",
                ruleDiagnostics = diagnostics,
                nextRotationIndex = rotationIndex
            )
        }
        if (anyEnabledRule && !anyValidEnabledRule) {
            return AutoEvaluationDecision(
                status = AutoEngineStatus.INVALID_RULES_ONLY,
                action = AutoActionKind.NONE,
                shouldApply = false,
                reasonCode = "ALL_ENABLED_RULES_INVALID",
                summary = "Enabled rules are invalid or missing their target presets",
                ruleDiagnostics = diagnostics,
                nextRotationIndex = rotationIndex
            )
        }

        // All triggers cleanly evaluated to inactive -> apply FallbackPolicy
        return when (settings.fallbackPolicy) {
            FallbackPolicy.KEEP_CURRENT -> AutoEvaluationDecision(
                status = AutoEngineStatus.NO_MATCH_KEPT,
                action = AutoActionKind.NONE,
                shouldApply = false,
                reasonCode = "FALLBACK_KEEP_CURRENT",
                summary = "No rule matched — keeping current presence",
                ruleDiagnostics = diagnostics,
                nextRotationIndex = rotationIndex
            )
            FallbackPolicy.APPLY_DEFAULT_PRESET -> {
                val fbPreset = presetsById[settings.fallbackPresetId]
                val fbAct = fbPreset?.let { runCatching { canonicalJson.decodeFromString<ActivityModel>(it.activityJson) }.getOrNull() }
                if (fbPreset != null && fbAct != null) {
                    val resolved = TemplateEngine.resolveActivity(fbAct, varCtx, nowMs, timeZone)
                    val sig = computePayloadSignature(resolved)
                    AutoEvaluationDecision(
                        status = AutoEngineStatus.FALLBACK_APPLIED,
                        action = AutoActionKind.PUBLISH_ACTIVITY,
                        targetActivity = resolved,
                        payloadSignature = sig,
                        shouldApply = sig != lastAppliedSignature,
                        winningPresetId = fbPreset.id,
                        winningPresetTitle = fbPreset.title,
                        reasonCode = "FALLBACK_DEFAULT_PRESET",
                        summary = "Fallback preset: ${fbPreset.title}",
                        ruleDiagnostics = diagnostics,
                        nextRotationIndex = rotationIndex
                    )
                } else {
                    AutoEvaluationDecision(
                        status = AutoEngineStatus.NO_MATCH_KEPT,
                        action = AutoActionKind.NONE,
                        shouldApply = false,
                        reasonCode = "FALLBACK_PRESET_MISSING",
                        summary = "Fallback preset not set or deleted — keeping current presence",
                        ruleDiagnostics = diagnostics,
                        nextRotationIndex = rotationIndex
                    )
                }
            }
            FallbackPolicy.CLEAR_PRESENCE -> {
                val shouldClear = lastAppliedSignature != CLEARED_SIGNATURE
                AutoEvaluationDecision(
                    status = AutoEngineStatus.FALLBACK_CLEARED,
                    action = AutoActionKind.CLEAR_PRESENCE,
                    payloadSignature = CLEARED_SIGNATURE,
                    shouldApply = shouldClear,
                    reasonCode = "FALLBACK_CLEAR_PRESENCE",
                    summary = "No rule matched — clearing presence",
                    ruleDiagnostics = diagnostics,
                    nextRotationIndex = rotationIndex
                )
            }
        }
    }

    private fun evaluateTrigger(
        trigger: TriggerType,
        param: String,
        snapshot: TriggerSnapshot,
        currentDay: ScheduleDay
    ): Triple<Boolean, String, String> = when (trigger) {
        TriggerType.CHARGING -> if (snapshot.isCharging) {
            Triple(true, "MATCH_CHARGING", "Device is charging")
        } else {
            Triple(false, "NOT_CHARGING", "Not charging")
        }
        TriggerType.AUDIO_OUTPUT -> if (snapshot.externalAudioConnected) {
            Triple(true, "MATCH_AUDIO_OUTPUT", "External audio connected")
        } else {
            Triple(false, "NO_EXTERNAL_AUDIO", "No external audio device")
        }
        TriggerType.TIME_SCHEDULE -> {
            val spec = PresenceScheduleSpec.parse(param)
            if (spec != null && spec.isActiveAt(currentDay, snapshot.currentMinuteOfDay)) {
                Triple(true, "MATCH_TIME_SCHEDULE", "Within ${spec.formatDaysSummary()} ${spec.formatTimeRange()}")
            } else {
                Triple(false, "OUTSIDE_TIME_SCHEDULE", "Outside ${spec?.let { "${it.formatDaysSummary()} ${it.formatTimeRange()}" } ?: param}")
            }
        }
        TriggerType.FOREGROUND_APP -> when (snapshot.foregroundAppState) {
            TriggerReadState.PERMISSION_MISSING -> Triple(false, "MISSING_USAGE_ACCESS", "Usage Access permission required")
            TriggerReadState.UNAVAILABLE, TriggerReadState.ERROR -> Triple(false, "FOREGROUND_UNAVAILABLE", "Foreground app unavailable")
            TriggerReadState.AVAILABLE -> {
                val target = param.trim()
                val fg = snapshot.foregroundAppPackage?.trim()
                if (!fg.isNullOrEmpty() && fg.equals(target, ignoreCase = true)) {
                    Triple(true, "MATCH_FOREGROUND_APP", "Foreground app matches $target")
                } else {
                    Triple(false, "FOREGROUND_APP_DIFFERENT", "Active app is ${fg ?: "none"}")
                }
            }
        }
        TriggerType.MEDIA_PLAYING -> when (snapshot.mediaState) {
            TriggerReadState.PERMISSION_MISSING -> Triple(false, "MISSING_MEDIA_ACCESS", "Notification Listener access required")
            TriggerReadState.UNAVAILABLE, TriggerReadState.ERROR -> Triple(false, "MEDIA_UNAVAILABLE", "Media state unavailable")
            TriggerReadState.AVAILABLE -> if (snapshot.mediaInfo?.isPlaying == true) {
                Triple(true, "MATCH_MEDIA_PLAYING", "Media playing: ${snapshot.mediaInfo.title}")
            } else {
                Triple(false, "MEDIA_NOT_PLAYING", "No active playback")
            }
        }
    }

    private fun parseHhMm(raw: String): Int? {
        val parts = raw.trim().split(':')
        if (parts.size != 2) return null
        val h = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull() ?: return null
        return if (h in 0..23 && m in 0..59) h * 60 + m else null
    }
}
