package phaindcrd.presenceforge.ui.quests

import android.content.Context
import android.content.Intent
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
import phaindcrd.presenceforge.service.ActiveQuestTimer
import phaindcrd.presenceforge.service.DeviceContextProvider
import phaindcrd.presenceforge.service.QuestTimerService
import phaindcrd.presenceforge.worker.QuestExpiryWorker
import javax.inject.Inject

enum class QuestBannerTone { INFO, SUCCESS, WARNING, ERROR }

data class QuestWorkspaceUiState(
    val searchQuery: String = "",
    val statusFilter: String = "ALL",
    val platformFilter: String = "ALL",
    val urgentOnly: Boolean = false,
    val activeWorkflow: QuestWorkflowSession? = null,
    val observations: Map<Long, ActivityVerificationSnapshot> = emptyMap(),
    val diagnosticIssues: List<QuestDiagnosticIssue> = emptyList(),
    val schedulePlan: MultiQuestSchedulePlan = MultiQuestSchedulePlan(emptyList(), emptyList(), emptySet()),
    val intelligence: QuestIntelligenceSummary = QuestIntelligenceSummary(0, 0, 0, 0, 0L, emptyList(), null),
    val statusBanner: String? = null,
    val statusTone: QuestBannerTone = QuestBannerTone.INFO,
    val hasUsageAccess: Boolean = false
)

/**
 * ViewModel for the Advanced Quest Workspace (Features 5-11).
 * Intentionally decoupled from PresenceKeeperService and AutomationCoordinator so Quest
 * workflows can never overwrite or interfere with Rich Presence publishing.
 */
@HiltViewModel
class QuestsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val questDao: QuestDao,
    private val orbsDao: OrbsDao,
    private val wishlistDao: WishlistDao,
    private val deviceContext: DeviceContextProvider
) : ViewModel() {

    val quests: StateFlow<List<QuestEntity>> = questDao.observeAll()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val orbsEntries: StateFlow<List<OrbsEntryEntity>> = orbsDao.observeAll()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val wishlist: StateFlow<List<WishlistItemEntity>> = wishlistDao.observeAll()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val activeTimer: StateFlow<ActiveQuestTimer> = QuestTimerService.timer
    val questEvents: StateFlow<List<QuestEventEntry>> = QuestEventLog.events

    private val _workspace = MutableStateFlow(QuestWorkspaceUiState())
    val workspace: StateFlow<QuestWorkspaceUiState> = _workspace.asStateFlow()

    init {
        QuestExpiryWorker.schedule(context)
        viewModelScope.launch {
            combine(quests, questEvents, activeTimer) { qList, evs, tmr ->
                Triple(qList, evs, tmr)
            }.collect { (qList, evs, tmr) ->
                recomputeWorkspace(qList, evs, tmr)
            }
        }
    }

    private suspend fun recomputeWorkspace(
        qList: List<QuestEntity>,
        evs: List<QuestEventEntry>,
        tmr: ActiveQuestTimer
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val hasUsage = deviceContext.hasUsageStatsPermission()
        val fgPkg = if (hasUsage) deviceContext.getForegroundAppPackage() else null

        val obsMap = LinkedHashMap<Long, ActivityVerificationSnapshot>()
        val allIssues = mutableListOf<QuestDiagnosticIssue>()
        for (q in qList) {
            val installed = q.packageName.trim().takeIf { it.isNotEmpty() }?.let(deviceContext::isPackageInstalled)
            val obs = ActivityVerificationMonitor.evaluate(
                LocalActivitySignalInput(
                    quest = q,
                    targetPackageInstalled = installed,
                    usageAccessGranted = hasUsage,
                    foregroundPackage = fgPkg,
                    activeLocalTimerQuestId = tmr.questId,
                    activeLocalTimerElapsedSec = tmr.elapsedSec,
                    nowMs = now
                )
            )
            obsMap[q.id] = obs
            allIssues += QuestFailureAnalyzer.analyzeQuest(
                quest = q,
                targetPackageInstalled = installed,
                usageAccessGranted = hasUsage,
                observation = obs,
                nowMs = now
            )
        }
        val plan = MultiQuestScheduler.analyzePlan(qList, now)
        val intel = QuestIntelligenceEngine.summarize(
            quests = qList,
            events = evs,
            installedChecker = deviceContext::isPackageInstalled,
            nowMs = now
        )
        _workspace.update { cur ->
            val wf = cur.activeWorkflow?.takeIf { active -> !active.isFinished && qList.any { it.id == active.questId } }
            cur.copy(
                activeWorkflow = wf,
                observations = obsMap,
                diagnosticIssues = allIssues,
                schedulePlan = plan,
                intelligence = intel,
                hasUsageAccess = hasUsage
            )
        }
    }

    fun onSearchChanged(q: String) = _workspace.update { it.copy(searchQuery = q.take(64)) }
    fun onStatusFilterChanged(key: String) = _workspace.update { it.copy(statusFilter = key) }
    fun onPlatformFilterChanged(key: String) = _workspace.update { it.copy(platformFilter = key) }
    fun onToggleUrgentOnly() = _workspace.update { it.copy(urgentOnly = !it.urgentOnly) }
    fun dismissStatusBanner() = _workspace.update { it.copy(statusBanner = null) }
    fun notifyBanner(message: String, tone: QuestBannerTone = QuestBannerTone.INFO) =
        _workspace.update { it.copy(statusBanner = message, statusTone = tone) }

    fun recheckActivitySignals(silent: Boolean = false) = viewModelScope.launch {
        recomputeWorkspace(quests.value, questEvents.value, activeTimer.value)
        if (!silent) {
            QuestEventLog.log(QuestLogSeverity.INFO, "QUEST_RECHECK", "Rechecked local Android app & permission signals.")
            _workspace.update {
                it.copy(
                    statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_rechecked),
                    statusTone = QuestBannerTone.SUCCESS
                )
            }
        }
    }

    fun addQuest(
        title: String,
        game: String,
        type: QuestType,
        platform: QuestPlatform = QuestPlatform.ANDROID,
        packageName: String = "",
        min: Int,
        reward: String,
        orbs: Int,
        days: Int,
        notes: String,
        checklist: List<QuestRequirementStep>? = null
    ) {
        if (title.isBlank()) return
        val now = System.currentTimeMillis()
        val safeMin = min.coerceIn(1, 600)
        val steps = checklist?.takeIf { it.isNotEmpty() } ?: QuestRequirementAnalyzer.buildDefaultChecklist(
            title = title.trim(),
            game = game.trim(),
            type = type,
            platform = platform,
            requiredMin = safeMin
        )
        viewModelScope.launch {
            val id = questDao.upsert(
                QuestEntity(
                    title = title.trim().take(80),
                    game = game.trim().take(60),
                    type = type.name,
                    requiredMin = safeMin,
                    reward = reward.trim().take(80),
                    rewardOrbs = orbs.coerceIn(0, 100_000),
                    startAt = now,
                    expireAt = now + days.coerceIn(1, 90) * 86_400_000L,
                    notes = notes.trim().take(400),
                    platform = platform.name,
                    packageName = packageName.trim().take(120),
                    sourceKind = QuestSourceKind.MANUAL.name,
                    checklistJson = QuestRequirementAnalyzer.encodeChecklist(steps)
                )
            )
            QuestEventLog.log(QuestLogSeverity.INFO, "QUEST_CREATED", "Added manual quest '${title.trim()}' (${platform.label})", questId = id)
        }
    }

    fun logQuickMinutes(q: QuestEntity, deltaMin: Int = 5) = viewModelScope.launch {
        val targetSec = q.requiredMin.coerceAtLeast(1) * 60L
        val nextSec = (q.loggedSec + deltaMin.coerceAtLeast(1) * 60L).coerceAtMost(targetSec * 2L)
        val nextStatus = QuestTimerService.resolvePostTimerStatus(q.status, nextSec, targetSec)
        questDao.updateProgress(q.id, nextSec, nextStatus)
        QuestEventLog.log(QuestLogSeverity.INFO, "QUEST_QUICK_LOG", "Logged +${deltaMin}m locally for '${q.title}'", questId = q.id)
        _workspace.update {
            it.copy(
                statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_logged_plus5m, q.title),
                statusTone = QuestBannerTone.SUCCESS
            )
        }
    }

    fun toggleChecklistStep(q: QuestEntity, stepId: String) = viewModelScope.launch {
        val steps = QuestRequirementAnalyzer.decodeChecklist(q.checklistJson).ifEmpty {
            QuestRequirementAnalyzer.buildDefaultChecklist(
                q.title,
                q.game,
                runCatching { QuestType.valueOf(q.type) }.getOrDefault(QuestType.PLAY),
                QuestPlatform.fromKey(q.platform),
                q.requiredMin
            )
        }
        val updated = steps.map { st ->
            if (st.id == stepId) st.copy(completed = !st.completed) else st
        }
        questDao.updateChecklist(q.id, QuestRequirementAnalyzer.encodeChecklist(updated))
        _workspace.update { cur ->
            val wf = cur.activeWorkflow
            if (wf != null && wf.questId == q.id) {
                val rebuilt = QuestWorkflowEngine.buildSession(q.id, q.title, updated)
                val synced = if (rebuilt.isFinished) {
                    null
                } else if (wf.paused) {
                    QuestWorkflowEngine.pause(rebuilt)
                } else {
                    QuestWorkflowEngine.startOrResume(rebuilt)
                }
                cur.copy(activeWorkflow = synced)
            } else cur
        }
    }

    fun startWorkflow(q: QuestEntity) {
        val existing = _workspace.value.activeWorkflow
        if (existing != null && !existing.isFinished && existing.questId != q.id) {
            QuestEventLog.log(
                QuestLogSeverity.WARN,
                "QUEST_WORKFLOW_CONFLICT",
                "Skipped starting '${q.title}' because '${existing.questTitle}' is already active.",
                questId = q.id
            )
            _workspace.update {
                it.copy(
                    statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_wf_conflict, existing.questTitle),
                    statusTone = QuestBannerTone.WARNING
                )
            }
            return
        }
        val checklist = QuestRequirementAnalyzer.decodeChecklist(q.checklistJson).ifEmpty {
            QuestRequirementAnalyzer.buildDefaultChecklist(
                q.title,
                q.game,
                runCatching { QuestType.valueOf(q.type) }.getOrDefault(QuestType.PLAY),
                QuestPlatform.fromKey(q.platform),
                q.requiredMin
            )
        }
        val built = QuestWorkflowEngine.buildSession(q.id, q.title, checklist)
        if (built.isFinished) {
            _workspace.update {
                it.copy(
                    activeWorkflow = null,
                    statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_wf_finished, q.title),
                    statusTone = QuestBannerTone.SUCCESS
                )
            }
            return
        }
        val started = QuestWorkflowEngine.startOrResume(built)
        _workspace.update {
            it.copy(
                activeWorkflow = started,
                statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_wf_started, q.title),
                statusTone = QuestBannerTone.INFO
            )
        }
        QuestEventLog.log(QuestLogSeverity.INFO, "QUEST_WF_START", "Started local workflow for '${q.title}'", questId = q.id)
    }

    fun pauseOrResumeWorkflow() {
        val cur = _workspace.value.activeWorkflow ?: return
        val next = if (cur.paused) QuestWorkflowEngine.startOrResume(cur) else QuestWorkflowEngine.pause(cur)
        _workspace.update { it.copy(activeWorkflow = next) }
        QuestEventLog.log(
            QuestLogSeverity.INFO,
            if (next.paused) "QUEST_WF_PAUSED" else "QUEST_WF_RESUMED",
            "${if (next.paused) "Paused" else "Resumed"} workflow for '${cur.questTitle}'",
            questId = cur.questId
        )
    }

    fun completeActiveWorkflowStep(stepId: String) {
        val cur = _workspace.value.activeWorkflow ?: return
        val next = QuestWorkflowEngine.completeStepLocally(cur, stepId)
        val finished = next.isFinished
        _workspace.update {
            if (finished) {
                it.copy(
                    activeWorkflow = null,
                    statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_wf_finished, cur.questTitle),
                    statusTone = QuestBannerTone.SUCCESS
                )
            } else {
                it.copy(activeWorkflow = next)
            }
        }
        val quest = quests.value.firstOrNull { it.id == cur.questId }
        if (quest != null) {
            viewModelScope.launch {
                val decoded = QuestRequirementAnalyzer.decodeChecklist(quest.checklistJson).ifEmpty {
                    QuestRequirementAnalyzer.buildDefaultChecklist(
                        quest.title,
                        quest.game,
                        runCatching { QuestType.valueOf(quest.type) }.getOrDefault(QuestType.PLAY),
                        QuestPlatform.fromKey(quest.platform),
                        quest.requiredMin
                    )
                }
                val synced = decoded.map { st ->
                    if (st.id == stepId) st.copy(completed = true) else st
                }
                questDao.updateChecklist(quest.id, QuestRequirementAnalyzer.encodeChecklist(synced))
                if (finished && QuestStatus.fromKey(quest.status) !in setOf(QuestStatus.DONE, QuestStatus.CLAIMED)) {
                    questDao.updateStatus(quest.id, QuestStatus.NEEDS_ATTENTION.name)
                }
            }
        }
    }

    fun cancelActiveWorkflow() {
        val cur = _workspace.value.activeWorkflow ?: return
        val canceled = QuestWorkflowEngine.cancel(cur)
        if (activeTimer.value.questId == cur.questId) {
            QuestTimerService.stop(context)
        }
        _workspace.update {
            it.copy(
                activeWorkflow = null,
                statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_wf_canceled, cur.questTitle),
                statusTone = QuestBannerTone.INFO
            )
        }
        QuestEventLog.log(QuestLogSeverity.INFO, "QUEST_WF_CANCELED", "Canceled workflow for '${canceled.questTitle}'", questId = cur.questId)
    }

    fun autoScheduleActiveQuests() = viewModelScope.launch {
        val suggested = MultiQuestScheduler.suggestNonOverlappingSlots(quests.value)
        if (suggested.isEmpty()) {
            _workspace.update {
                it.copy(
                    statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_sched_none),
                    statusTone = QuestBannerTone.WARNING
                )
            }
            return@launch
        }
        suggested.forEach { (id, window) ->
            questDao.updateSchedule(id, window.first, window.second)
        }
        QuestEventLog.log(QuestLogSeverity.INFO, "QUEST_AUTO_SCHEDULED", "Scheduled ${suggested.size} non-overlapping quest session(s).")
        _workspace.update {
            it.copy(
                statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_sched_done, suggested.size),
                statusTone = QuestBannerTone.SUCCESS
            )
        }
    }

    fun clearQuestSchedule(id: Long) = viewModelScope.launch {
        questDao.updateSchedule(id, 0L, 0L)
        QuestEventLog.log(QuestLogSeverity.INFO, "QUEST_SCHED_CLEARED", "Cleared schedule for quest #$id", questId = id)
    }

    fun launchTargetApp(q: QuestEntity): Boolean {
        val pkg = q.packageName.trim()
        if (pkg.isEmpty()) {
            _workspace.update {
                it.copy(
                    statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_no_package, q.title),
                    statusTone = QuestBannerTone.WARNING
                )
            }
            return false
        }
        val ok = runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage(pkg) ?: return@runCatching false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (ok) {
            QuestEventLog.log(QuestLogSeverity.INFO, "QUEST_APP_LAUNCHED", "Launched $pkg for '${q.title}'", questId = q.id)
        } else {
            QuestEventLog.log(QuestLogSeverity.WARN, "QUEST_APP_MISSING", "Could not launch $pkg (not installed)", questId = q.id)
            _workspace.update { cur ->
                val wf = cur.activeWorkflow
                val nextWf = if (wf != null && wf.questId == q.id) {
                    wf.steps.firstOrNull { it.kind == RequirementKind.LAUNCH_APP }?.let { step ->
                        QuestWorkflowEngine.failStep(wf, step.stepId, "App $pkg is not installed")
                    } ?: wf
                } else wf
                cur.copy(
                    activeWorkflow = nextWf,
                    statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_app_not_installed, pkg),
                    statusTone = QuestBannerTone.ERROR
                )
            }
        }
        return ok
    }

    fun exportQuestsJson(): String = QuestIntelligenceEngine.exportJson(quests.value)
    fun exportQuestsCsv(): String = QuestIntelligenceEngine.exportCsv(quests.value)

    fun importQuestsJson(raw: String) = viewModelScope.launch {
        val parsed = withContext(Dispatchers.Default) { QuestIntelligenceEngine.importJson(raw) }
        parsed.onSuccess { list ->
            list.forEach { questDao.upsert(it) }
            QuestEventLog.log(QuestLogSeverity.INFO, "QUEST_IMPORT_OK", "Imported ${list.size} quest(s) from JSON.")
            _workspace.update {
                it.copy(
                    statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_imported, list.size),
                    statusTone = QuestBannerTone.SUCCESS
                )
            }
        }.onFailure { err ->
            val msg = err.message ?: err.javaClass.simpleName
            QuestEventLog.log(QuestLogSeverity.ERROR, "QUEST_IMPORT_ERR", "Quest JSON import failed: $msg")
            _workspace.update {
                it.copy(
                    statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_err_import_failed, msg),
                    statusTone = QuestBannerTone.ERROR
                )
            }
        }
    }

    fun clearQuestEvents() {
        QuestEventLog.clear()
    }

    fun cycleStatus(q: QuestEntity) {
        val next = QuestStatus.fromKey(q.status).next()
        viewModelScope.launch {
            questDao.updateStatus(q.id, next.name)
            QuestEventLog.log(QuestLogSeverity.INFO, "QUEST_STATUS", "Updated '${q.title}' status to ${next.label}", questId = q.id)
            if (next == QuestStatus.CLAIMED && q.rewardOrbs > 0) {
                val expectedNote = "Claimed: ${q.title}"
                val alreadyLogged = orbsEntries.value.any {
                    it.note == expectedNote && it.deltaOrbs == q.rewardOrbs
                }
                if (!alreadyLogged) {
                    orbsDao.insert(OrbsEntryEntity(note = expectedNote, deltaOrbs = q.rewardOrbs))
                }
            }
        }
    }

    fun markCompletedConfirmed(q: QuestEntity) = viewModelScope.launch {
        questDao.updateStatus(q.id, QuestStatus.DONE.name)
        QuestEventLog.log(QuestLogSeverity.INFO, "QUEST_CONFIRMED_DONE", "User confirmed completion in Discord for '${q.title}'", questId = q.id)
    }

    fun deleteQuest(id: Long) = viewModelScope.launch {
        if (QuestTimerService.timer.value.questId == id) {
            QuestTimerService.stop(context)
        }
        questDao.deleteById(id)
        QuestEventLog.log(QuestLogSeverity.INFO, "QUEST_DELETED", "Deleted quest #$id", questId = id)
    }

    fun startTimer(id: Long) = QuestTimerService.start(context, id)
    fun toggleTimerPause() = QuestTimerService.togglePause(context)
    fun stopTimer() = QuestTimerService.stop(context)
    fun addOrbsEntry(note: String, delta: Int) { if (delta != 0) viewModelScope.launch { orbsDao.insert(OrbsEntryEntity(note = note.trim().ifEmpty { "Orbs" }, deltaOrbs = delta)) } }
    fun deleteOrbsEntry(id: Long) = viewModelScope.launch { orbsDao.deleteById(id) }
    fun addWishlistItem(name: String, cost: Int) { if (name.isNotBlank() && cost > 0) viewModelScope.launch { wishlistDao.upsert(WishlistItemEntity(name = name.trim(), costOrbs = cost)) } }
    fun deleteWishlistItem(id: Long) = viewModelScope.launch { wishlistDao.deleteById(id) }

    fun openDiscordApp(): Boolean {
        val ok = runCatching {
            val intent = context.packageManager.getLaunchIntentForPackage("com.discord") ?: return@runCatching false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
        if (!ok) {
            _workspace.update {
                it.copy(
                    statusBanner = context.getString(phaindcrd.presenceforge.R.string.vm_quest_discord_missing),
                    statusTone = QuestBannerTone.WARNING
                )
            }
        }
        return ok
    }
}
