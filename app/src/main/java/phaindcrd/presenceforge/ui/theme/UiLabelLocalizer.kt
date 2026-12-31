package phaindcrd.presenceforge.ui.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import phaindcrd.presenceforge.R
import phaindcrd.presenceforge.data.db.*
import phaindcrd.presenceforge.domain.*
import phaindcrd.presenceforge.engine.ActivityType
import phaindcrd.presenceforge.engine.PartyPrivacy
import phaindcrd.presenceforge.engine.StatusDisplay
import phaindcrd.presenceforge.engine.TimeMode

/**
 * Centralized UI localization mappers so domain/engine enums, diagnostics, schedule day summaries,
 * and Quest status/failure labels always render 100% in the user's selected app language across
 * all 13 supported locales without coupling pure JVM domain models to Android Resources.
 */
object UiLabelLocalizer {

    @StringRes
    fun activityTypeRes(type: ActivityType): Int = when (type) {
        ActivityType.PLAYING -> R.string.act_type_playing
        ActivityType.STREAMING -> R.string.act_type_streaming
        ActivityType.LISTENING -> R.string.act_type_listening
        ActivityType.WATCHING -> R.string.act_type_watching
        ActivityType.CUSTOM_STATUS -> R.string.act_type_custom
        ActivityType.COMPETING -> R.string.act_type_competing
        ActivityType.HANG_STATUS -> R.string.act_type_hang
    }

    @StringRes
    fun statusDisplayRes(display: StatusDisplay): Int = when (display) {
        StatusDisplay.NAME -> R.string.act_status_name
        StatusDisplay.STATE -> R.string.act_status_state
        StatusDisplay.DETAILS -> R.string.act_status_details
    }

    @StringRes
    fun partyPrivacyRes(privacy: PartyPrivacy): Int = when (privacy) {
        PartyPrivacy.PRIVATE -> R.string.act_privacy_private
        PartyPrivacy.PUBLIC -> R.string.act_privacy_public
    }

    @StringRes
    fun timeModeRes(mode: TimeMode): Int = when (mode) {
        TimeMode.NONE -> R.string.time_mode_none
        TimeMode.COUNT_UP_NOW -> R.string.time_mode_elapsed_now
        TimeMode.COUNT_UP_PAST -> R.string.time_mode_elapsed_past
        TimeMode.COUNTDOWN_DURATION -> R.string.time_mode_countdown_dur
        TimeMode.COUNTDOWN_EXACT -> R.string.time_mode_countdown_epoch
        TimeMode.LOOPING -> R.string.time_mode_looping
        TimeMode.START_AND_END -> R.string.time_mode_start_end
    }

    @StringRes
    fun experimentalPreviewNoteRes(type: ActivityType): Int? = when (type) {
        ActivityType.STREAMING -> R.string.preview_note_streaming
        ActivityType.CUSTOM_STATUS -> R.string.preview_note_custom_status
        ActivityType.HANG_STATUS -> R.string.preview_note_hang_status
        else -> null
    }

    @StringRes
    fun triggerTypeRes(trigger: TriggerType): Int = when (trigger) {
        TriggerType.TIME_SCHEDULE -> R.string.trig_time_schedule
        TriggerType.CHARGING -> R.string.trig_charging
        TriggerType.AUDIO_OUTPUT -> R.string.trig_audio_output
        TriggerType.FOREGROUND_APP -> R.string.trig_foreground_app
        TriggerType.MEDIA_PLAYING -> R.string.trig_media_playing
    }

    @StringRes
    fun scheduleDayRes(day: ScheduleDay): Int = when (day) {
        ScheduleDay.MON -> R.string.day_mon
        ScheduleDay.TUE -> R.string.day_tue
        ScheduleDay.WED -> R.string.day_wed
        ScheduleDay.THU -> R.string.day_thu
        ScheduleDay.FRI -> R.string.day_fri
        ScheduleDay.SAT -> R.string.day_sat
        ScheduleDay.SUN -> R.string.day_sun
    }

    @Composable
    fun formatScheduleDays(spec: PresenceScheduleSpec): String = when (spec.days) {
        ScheduleDay.ALL -> stringResource(R.string.day_preset_everyday)
        ScheduleDay.WEEKDAYS -> stringResource(R.string.day_preset_weekdays)
        ScheduleDay.WEEKENDS -> stringResource(R.string.day_preset_weekends)
        else -> ScheduleDay.entries
            .filter { it in spec.days }
            .map { stringResource(scheduleDayRes(it)) }
            .joinToString(", ")
    }

    @StringRes
    fun questTypeRes(type: QuestType): Int = when (type) {
        QuestType.PLAY -> R.string.quest_type_play
        QuestType.WATCH -> R.string.quest_type_watch
        QuestType.OTHER -> R.string.quest_type_other
    }

    @StringRes
    fun questPlatformRes(platform: QuestPlatform): Int = when (platform) {
        QuestPlatform.ANDROID -> R.string.about_android_label
        QuestPlatform.PC -> R.string.quest_plat_pc
        QuestPlatform.CONSOLE -> R.string.quest_plat_console
        QuestPlatform.ANY -> R.string.quest_plat_any
    }

    @StringRes
    fun questSourceRes(source: QuestSourceKind): Int = when (source) {
        QuestSourceKind.MANUAL -> R.string.quest_src_manual
        QuestSourceKind.IMPORTED -> R.string.quest_src_imported
        QuestSourceKind.LOCALLY_OBSERVED -> R.string.quest_src_observed
    }

    @StringRes
    fun questStatusRes(status: QuestStatus): Int = when (status) {
        QuestStatus.TODO -> R.string.quest_st_todo
        QuestStatus.DOING -> R.string.quest_st_doing
        QuestStatus.NEEDS_ATTENTION -> R.string.quest_st_attention
        QuestStatus.DONE -> R.string.quest_st_done
        QuestStatus.CLAIMED -> R.string.quest_st_claimed
        QuestStatus.UNKNOWN -> R.string.quest_st_unknown
    }

    @StringRes
    fun verificationLevelRes(level: VerificationLevel): Int = when (level) {
        VerificationLevel.UNAVAILABLE -> R.string.quest_ver_unavailable
        VerificationLevel.APP_DETECTED -> R.string.quest_ver_app_detected
        VerificationLevel.ACTIVITY_OBSERVED -> R.string.quest_ver_activity_observed
        VerificationLevel.REQUIREMENT_POTENTIALLY_SATISFIED -> R.string.quest_ver_potentially_met
        VerificationLevel.DISCORD_COMPLETION_CONFIRMED -> R.string.quest_ver_confirmed
    }

    @StringRes
    fun causeCertaintyRes(certainty: CauseCertainty): Int = when (certainty) {
        CauseCertainty.CONFIRMED -> R.string.quest_cert_confirmed
        CauseCertainty.POSSIBLE -> R.string.quest_cert_possible
        CauseCertainty.UNKNOWN -> R.string.quest_cert_unknown
    }

    @StringRes
    fun workflowStepStateRes(state: WorkflowStepState): Int = when (state) {
        WorkflowStepState.PENDING -> R.string.quest_wf_st_pending
        WorkflowStepState.READY -> R.string.quest_wf_st_ready
        WorkflowStepState.RUNNING -> R.string.quest_wf_st_running
        WorkflowStepState.PAUSED -> R.string.quest_wf_st_paused
        WorkflowStepState.NEEDS_USER_ACTION -> R.string.quest_wf_st_action
        WorkflowStepState.COMPLETED_LOCALLY -> R.string.quest_wf_st_done
        WorkflowStepState.FAILED -> R.string.quest_wf_st_failed
        WorkflowStepState.SKIPPED -> R.string.quest_wf_st_skipped
        WorkflowStepState.CANCELED -> R.string.quest_wf_st_canceled
    }

    @StringRes
    fun extractionConfidenceRes(confidence: ExtractionConfidence): Int = when (confidence) {
        ExtractionConfidence.EXPLICIT -> R.string.quest_conf_explicit
        ExtractionConfidence.INFERRED -> R.string.quest_conf_inferred
        ExtractionConfidence.UNCERTAIN -> R.string.quest_conf_uncertain
    }

    @Composable
    fun questIssueSummary(issue: QuestDiagnosticIssue): String = when (issue.code) {
        "QUEST_EXPIRED" -> stringResource(R.string.quests_issue_expired_sum)
        "QUEST_NON_ANDROID_PLATFORM" -> stringResource(R.string.quests_issue_platform_sum)
        "QUEST_APP_MISSING" -> stringResource(R.string.quests_issue_missing_app_sum)
        "QUEST_USAGE_ACCESS_MISSING" -> stringResource(R.string.quests_issue_usage_sum)
        "QUEST_MISSED_WINDOW" -> stringResource(R.string.quests_issue_missed_sum)
        "QUEST_STALE_OBSERVATION" -> stringResource(R.string.quests_issue_stale_sum)
        "QUEST_AWAITING_DISCORD_CONFIRM" -> stringResource(R.string.quests_issue_awaiting_sum)
        "QUEST_CAUSE_UNKNOWN" -> stringResource(R.string.quests_issue_unknown_sum)
        else -> issue.summary
    }

    @Composable
    fun questIssueHint(issue: QuestDiagnosticIssue): String = when (issue.code) {
        "QUEST_EXPIRED" -> stringResource(R.string.quests_issue_expired_hint)
        "QUEST_NON_ANDROID_PLATFORM" -> stringResource(R.string.quests_issue_platform_hint)
        "QUEST_APP_MISSING" -> stringResource(R.string.quests_issue_missing_app_hint)
        "QUEST_USAGE_ACCESS_MISSING" -> stringResource(R.string.quests_issue_usage_hint)
        "QUEST_MISSED_WINDOW" -> stringResource(R.string.quests_issue_missed_hint)
        "QUEST_STALE_OBSERVATION" -> stringResource(R.string.quests_issue_stale_hint)
        "QUEST_AWAITING_DISCORD_CONFIRM" -> stringResource(R.string.quests_issue_awaiting_hint)
        "QUEST_CAUSE_UNKNOWN" -> stringResource(R.string.quests_issue_unknown_hint)
        else -> issue.recoveryHint
    }

    @Composable
    fun diagCheckTitle(item: DiagnosticCheckItem): String = when (item.code) {
        "DIAG_DISCORD_APP" -> stringResource(R.string.diag_title_discord_app)
        "DIAG_SDK_MODE", "DIAG_SDK_ATTACH" -> stringResource(R.string.diag_title_sdk)
        "DIAG_APP_ID" -> stringResource(R.string.diag_title_app_id)
        "DIAG_RP_SYNC" -> stringResource(R.string.diag_title_rp_sync)
        "DIAG_PERM_NOTIF" -> stringResource(R.string.diag_title_notif)
        "DIAG_BATTERY" -> stringResource(R.string.diag_title_battery)
        "DIAG_PERM_USAGE" -> stringResource(R.string.diag_title_usage)
        "DIAG_PERM_MEDIA" -> stringResource(R.string.diag_title_media)
        "DIAG_LOCAL_CONFIG" -> stringResource(R.string.diag_title_local_config)
        "DIAG_ARTWORK" -> stringResource(R.string.diag_title_artwork)
        else -> item.title
    }
}
