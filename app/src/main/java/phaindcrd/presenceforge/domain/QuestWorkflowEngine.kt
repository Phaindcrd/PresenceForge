package phaindcrd.presenceforge.domain

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import phaindcrd.presenceforge.service.DiagnosticsLogger
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class WorkflowStepState {
    PENDING,
    READY,
    RUNNING,
    PAUSED,
    NEEDS_USER_ACTION,
    COMPLETED_LOCALLY,
    FAILED,
    SKIPPED,
    CANCELED
}

data class QuestWorkflowStep(
    val stepId: String,
    val title: String,
    val kind: RequirementKind,
    val state: WorkflowStepState,
    val prerequisiteStepId: String? = null,
    val detail: String = ""
)

data class QuestWorkflowSession(
    val questId: Long,
    val questTitle: String,
    val steps: List<QuestWorkflowStep>,
    val activeStepIndex: Int = 0,
    val startedAtMs: Long = System.currentTimeMillis(),
    val paused: Boolean = false,
    val canceled: Boolean = false
) {
    val isFinished: Boolean
        get() = canceled || steps.all {
            it.state == WorkflowStepState.COMPLETED_LOCALLY || it.state == WorkflowStepState.SKIPPED
        }

    val currentStep: QuestWorkflowStep?
        get() = steps.getOrNull(activeStepIndex)
}

enum class QuestLogSeverity { INFO, WARN, ERROR }

data class QuestEventEntry(
    val timestampMs: Long,
    val formattedTime: String,
    val questId: Long?,
    val severity: QuestLogSeverity,
    val code: String,
    val message: String
)

/**
 * Bounded, redacted Quest operation event log (kept separate from Presence diagnostics while
 * sharing the same redaction sanitizer).
 */
object QuestEventLog {
    const val MAX_EVENTS = 100
    private val lock = Any()
    private val buffer = ArrayDeque<QuestEventEntry>(MAX_EVENTS)
    private val _events = MutableStateFlow<List<QuestEventEntry>>(emptyList())
    val events: StateFlow<List<QuestEventEntry>> = _events.asStateFlow()

    fun log(
        severity: QuestLogSeverity,
        code: String,
        message: String,
        questId: Long? = null,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(nowMs))
        val entry = QuestEventEntry(
            timestampMs = nowMs,
            formattedTime = ts,
            questId = questId,
            severity = severity,
            code = code.take(32),
            message = DiagnosticsLogger.redactSensitive(message)
        )
        synchronized(lock) {
            if (buffer.size >= MAX_EVENTS) buffer.removeFirst()
            buffer.addLast(entry)
            _events.value = buffer.toList()
        }
    }

    fun clear() {
        synchronized(lock) {
            buffer.clear()
            _events.value = emptyList()
        }
    }
}

/**
 * Deterministic, single-active-workflow engine for permitted local Quest steps.
 * Enforces prerequisite ordering, idempotent retries, pause/resume/cancel, and prevents
 * conflicting parallel Quest sessions. Never touches Rich Presence publishing or fakes progress.
 */
object QuestWorkflowEngine {

    fun buildSession(
        questId: Long,
        questTitle: String,
        checklist: List<QuestRequirementStep>,
        nowMs: Long = System.currentTimeMillis()
    ): QuestWorkflowSession {
        val steps = checklist.mapIndexed { idx, req ->
            val prevId = if (idx > 0) checklist[idx - 1].id else null
            val initialState = when {
                req.completed -> WorkflowStepState.COMPLETED_LOCALLY
                idx == 0 || checklist.take(idx).all { it.completed } -> {
                    if (req.kind == RequirementKind.ACCEPT_IN_DISCORD || req.kind == RequirementKind.MANUAL_VERIFICATION) {
                        WorkflowStepState.NEEDS_USER_ACTION
                    } else {
                        WorkflowStepState.READY
                    }
                }
                else -> WorkflowStepState.PENDING
            }
            QuestWorkflowStep(
                stepId = req.id,
                title = req.title,
                kind = req.kind,
                state = initialState,
                prerequisiteStepId = prevId,
                detail = req.note
            )
        }
        val firstIncomplete = steps.indexOfFirst {
            it.state != WorkflowStepState.COMPLETED_LOCALLY && it.state != WorkflowStepState.SKIPPED
        }.coerceAtLeast(0)
        return QuestWorkflowSession(
            questId = questId,
            questTitle = questTitle,
            steps = steps,
            activeStepIndex = firstIncomplete,
            startedAtMs = nowMs
        )
    }

    fun startOrResume(session: QuestWorkflowSession): QuestWorkflowSession {
        if (session.canceled || session.steps.isEmpty()) return session
        val idx = session.steps.indexOfFirst {
            it.state != WorkflowStepState.COMPLETED_LOCALLY && it.state != WorkflowStepState.SKIPPED
        }
        if (idx < 0) return session.copy(paused = false)
        val updated = session.steps.mapIndexed { i, step ->
            if (i == idx) {
                val targetState = if (step.kind == RequirementKind.ACCEPT_IN_DISCORD || step.kind == RequirementKind.MANUAL_VERIFICATION || step.kind == RequirementKind.WATCH_CONTENT) {
                    WorkflowStepState.NEEDS_USER_ACTION
                } else {
                    WorkflowStepState.RUNNING
                }
                step.copy(state = targetState)
            } else step
        }
        return session.copy(steps = updated, activeStepIndex = idx, paused = false)
    }

    fun pause(session: QuestWorkflowSession): QuestWorkflowSession {
        if (session.canceled) return session
        val updated = session.steps.map { step ->
            if (step.state == WorkflowStepState.RUNNING) step.copy(state = WorkflowStepState.PAUSED) else step
        }
        return session.copy(steps = updated, paused = true)
    }

    fun completeStepLocally(session: QuestWorkflowSession, stepId: String): QuestWorkflowSession {
        val idx = session.steps.indexOfFirst { it.stepId == stepId }
        if (idx < 0) return session
        // Enforce prerequisite completion before marking a later step complete
        val prereqId = session.steps[idx].prerequisiteStepId
        if (prereqId != null) {
            val prereq = session.steps.firstOrNull { it.stepId == prereqId }
            if (prereq != null && prereq.state != WorkflowStepState.COMPLETED_LOCALLY && prereq.state != WorkflowStepState.SKIPPED) {
                return session
            }
        }
        val nextSteps = session.steps.mapIndexed { i, step ->
            when {
                i == idx -> step.copy(state = WorkflowStepState.COMPLETED_LOCALLY)
                i == idx + 1 && step.state == WorkflowStepState.PENDING -> step.copy(
                    state = if (step.kind == RequirementKind.MANUAL_VERIFICATION || step.kind == RequirementKind.ACCEPT_IN_DISCORD) {
                        WorkflowStepState.NEEDS_USER_ACTION
                    } else {
                        WorkflowStepState.READY
                    }
                )
                else -> step
            }
        }
        val nextActive = nextSteps.indexOfFirst {
            it.state != WorkflowStepState.COMPLETED_LOCALLY && it.state != WorkflowStepState.SKIPPED
        }.let { if (it < 0) (nextSteps.size - 1).coerceAtLeast(0) else it }
        return session.copy(steps = nextSteps, activeStepIndex = nextActive)
    }

    fun failStep(session: QuestWorkflowSession, stepId: String, reason: String): QuestWorkflowSession {
        val updated = session.steps.map { step ->
            if (step.stepId == stepId) step.copy(state = WorkflowStepState.FAILED, detail = reason.take(140)) else step
        }
        return session.copy(steps = updated, paused = true)
    }

    fun retryFailedStep(session: QuestWorkflowSession, stepId: String): QuestWorkflowSession {
        val idx = session.steps.indexOfFirst { it.stepId == stepId }
        if (idx < 0 || session.steps[idx].state != WorkflowStepState.FAILED) return session
        val updated = session.steps.mapIndexed { i, step ->
            if (i == idx) step.copy(state = WorkflowStepState.READY) else step
        }
        return session.copy(steps = updated, activeStepIndex = idx, paused = false)
    }

    fun cancel(session: QuestWorkflowSession): QuestWorkflowSession {
        val updated = session.steps.map { step ->
            if (step.state == WorkflowStepState.RUNNING || step.state == WorkflowStepState.PAUSED || step.state == WorkflowStepState.READY) {
                step.copy(state = WorkflowStepState.CANCELED)
            } else step
        }
        return session.copy(steps = updated, paused = false, canceled = true)
    }
}
