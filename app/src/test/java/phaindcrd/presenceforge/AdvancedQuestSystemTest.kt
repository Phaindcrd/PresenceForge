package phaindcrd.presenceforge

import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.data.db.QuestEntity
import phaindcrd.presenceforge.data.db.QuestPlatform
import phaindcrd.presenceforge.data.db.QuestSourceKind
import phaindcrd.presenceforge.data.db.QuestStatus
import phaindcrd.presenceforge.data.db.QuestType
import phaindcrd.presenceforge.domain.*

class AdvancedQuestSystemTest {

    @Test
    fun schedulerExecutionHistoryCodecBoundsToThirtyEntriesAndRoundTrips() {
        var current = emptyList<SchedulerExecutionRecord>()
        var encoded = ""
        for (i in 1..40) {
            val pair = SchedulerExecutionHistoryCodec.appendAndEncode(
                current,
                SchedulerExecutionRecord(
                    timestampMs = 1_700_000_000_000L + i * 1000L,
                    ruleId = i.toLong(),
                    ruleTitle = "Rule $i",
                    outcome = if (i % 2 == 0) SchedulerExecutionOutcome.UNVERIFIED else SchedulerExecutionOutcome.SKIPPED,
                    reason = "Reason $i"
                )
            )
            current = pair.first
            encoded = pair.second
        }
        assertEquals(SchedulerExecutionHistoryCodec.MAX_RECORDS, current.size)
        val decoded = SchedulerExecutionHistoryCodec.decode(encoded)
        assertEquals(SchedulerExecutionHistoryCodec.MAX_RECORDS, decoded.size)
        assertEquals("Rule 11", decoded.first().ruleTitle)
        assertEquals("Rule 40", decoded.last().ruleTitle)
    }

    @Test
    fun questRequirementAnalyzerExtractsDurationPlatformOrbsAndMarksUncertainFieldsHonestly() {
        val parsed = QuestRequirementAnalyzer.analyzeDescription(
            "Play Genshin Impact for 30 minutes on Android to earn 700 Orbs."
        )
        assertEquals(QuestType.PLAY, parsed.suggestedType)
        assertEquals(QuestPlatform.ANDROID, parsed.suggestedPlatform)
        assertEquals(30, parsed.suggestedDurationMin)
        assertEquals(700, parsed.suggestedOrbs)
        assertTrue(parsed.steps.any { it.kind == RequirementKind.ACCEPT_IN_DISCORD })
        assertTrue(parsed.steps.any { it.kind == RequirementKind.PLAY_DURATION && it.durationMinutes == 30 })
        assertTrue(parsed.steps.any { it.kind == RequirementKind.MANUAL_VERIFICATION })

        // Missing duration & PC-only description must emit explicit warnings and mark UNCERTAIN
        val pcVague = QuestRequirementAnalyzer.analyzeDescription("Stream indie game on PC Desktop for rewards.")
        assertEquals(QuestPlatform.PC, pcVague.suggestedPlatform)
        assertTrue(pcVague.warnings.any { it.contains("PC/Desktop", ignoreCase = true) })
        assertTrue(pcVague.warnings.any { it.contains("No duration found", ignoreCase = true) })
        assertTrue(pcVague.steps.any { it.confidence == ExtractionConfidence.UNCERTAIN })
    }

    @Test
    fun questWorkflowEngineEnforcesPrerequisitesPauseResumeRetryAndCancel() {
        val checklist = QuestRequirementAnalyzer.buildDefaultChecklist(
            title = "Valorant Mobile Quest",
            game = "Valorant",
            type = QuestType.PLAY,
            platform = QuestPlatform.ANDROID,
            requiredMin = 15
        )
        var session = QuestWorkflowEngine.buildSession(1L, "Valorant Mobile Quest", checklist, nowMs = 1_000L)
        assertEquals(4, session.steps.size)
        assertEquals(WorkflowStepState.NEEDS_USER_ACTION, session.steps[0].state)
        assertEquals(WorkflowStepState.PENDING, session.steps[1].state)

        // Attempting to complete step 2 before step 1 prerequisite must be ignored
        val skippedAhead = QuestWorkflowEngine.completeStepLocally(session, session.steps[1].stepId)
        assertEquals(WorkflowStepState.PENDING, skippedAhead.steps[1].state)

        // Complete step 1 unlocks step 2
        session = QuestWorkflowEngine.completeStepLocally(session, session.steps[0].stepId)
        assertEquals(WorkflowStepState.COMPLETED_LOCALLY, session.steps[0].state)
        assertEquals(WorkflowStepState.READY, session.steps[1].state)

        // Start -> Pause -> Fail -> Retry -> Cancel transitions
        session = QuestWorkflowEngine.startOrResume(session)
        assertEquals(WorkflowStepState.RUNNING, session.steps[1].state)
        session = QuestWorkflowEngine.pause(session)
        assertTrue(session.paused)
        assertEquals(WorkflowStepState.PAUSED, session.steps[1].state)

        session = QuestWorkflowEngine.failStep(session, session.steps[1].stepId, "App missing")
        assertEquals(WorkflowStepState.FAILED, session.steps[1].state)
        session = QuestWorkflowEngine.retryFailedStep(session, session.steps[1].stepId)
        assertEquals(WorkflowStepState.READY, session.steps[1].state)

        session = QuestWorkflowEngine.cancel(session)
        assertTrue(session.canceled)
        assertTrue(session.isFinished)
    }

    @Test
    fun activityVerificationMonitorStrictlySeparatesLocalSignalsFromDiscordCompletion() {
        val now = 1_750_000_000_000L
        val androidQuest = QuestEntity(
            id = 7L,
            title = "Play Test",
            game = "TestGame",
            requiredMin = 15,
            loggedSec = 100L,
            platform = QuestPlatform.ANDROID.name,
            packageName = "com.example.game",
            status = QuestStatus.DOING.name,
            expireAt = now + 86_400_000L
        )

        // 1. Installed only -> APP_DETECTED
        val installedOnly = ActivityVerificationMonitor.evaluate(
            LocalActivitySignalInput(androidQuest, targetPackageInstalled = true, usageAccessGranted = false, foregroundPackage = null, activeLocalTimerQuestId = -1L, activeLocalTimerElapsedSec = 0L, nowMs = now)
        )
        assertEquals(VerificationLevel.APP_DETECTED, installedOnly.level)

        // 2. Foreground match via Usage Access -> ACTIVITY_OBSERVED
        val fgMatch = ActivityVerificationMonitor.evaluate(
            LocalActivitySignalInput(androidQuest, targetPackageInstalled = true, usageAccessGranted = true, foregroundPackage = "com.example.game", activeLocalTimerQuestId = -1L, activeLocalTimerElapsedSec = 0L, nowMs = now)
        )
        assertEquals(VerificationLevel.ACTIVITY_OBSERVED, fgMatch.level)

        // 3. Local timer met target -> REQUIREMENT_POTENTIALLY_SATISFIED (NEVER DISCORD_COMPLETION_CONFIRMED)
        val targetMet = ActivityVerificationMonitor.evaluate(
            LocalActivitySignalInput(androidQuest.copy(loggedSec = 900L), targetPackageInstalled = true, usageAccessGranted = true, foregroundPackage = "com.example.game", activeLocalTimerQuestId = -1L, activeLocalTimerElapsedSec = 0L, nowMs = now)
        )
        assertEquals(VerificationLevel.REQUIREMENT_POTENTIALLY_SATISFIED, targetMet.level)

        // 4. Explicit user confirmation -> DISCORD_COMPLETION_CONFIRMED
        val userConfirmed = ActivityVerificationMonitor.evaluate(
            LocalActivitySignalInput(androidQuest.copy(status = QuestStatus.DONE.name), targetPackageInstalled = true, usageAccessGranted = false, foregroundPackage = null, activeLocalTimerQuestId = -1L, activeLocalTimerElapsedSec = 0L, nowMs = now)
        )
        assertEquals(VerificationLevel.DISCORD_COMPLETION_CONFIRMED, userConfirmed.level)

        // 5. PC Quest -> UNAVAILABLE (honest Android boundary) + stale detection
        val pcQuest = androidQuest.copy(platform = QuestPlatform.PC.name)
        val pcObs = ActivityVerificationMonitor.evaluate(
            LocalActivitySignalInput(pcQuest, targetPackageInstalled = null, usageAccessGranted = false, foregroundPackage = null, activeLocalTimerQuestId = -1L, activeLocalTimerElapsedSec = 0L, nowMs = now)
        )
        assertEquals(VerificationLevel.UNAVAILABLE, pcObs.level)
        assertTrue(ActivityVerificationMonitor.withStaleFlag(fgMatch, now + ActivityVerificationMonitor.STALE_THRESHOLD_MS + 1000L).stale)
    }

    @Test
    fun multiQuestSchedulerDetectsConflictsAndSuggestsNonOverlappingUrgencyOrderedSlots() {
        val now = 1_750_000_000_000L
        val qUrgent = QuestEntity(
            id = 1L, title = "Urgent Quest", game = "GameA", requiredMin = 15,
            expireAt = now + 4L * 3_600_000L,
            scheduledStartAt = now + 600_000L, scheduledEndAt = now + 1_800_000L
        )
        val qOverlap = QuestEntity(
            id = 2L, title = "Later Quest", game = "GameB", requiredMin = 20,
            expireAt = now + 48L * 3_600_000L,
            scheduledStartAt = now + 1_200_000L, scheduledEndAt = now + 2_400_000L
        )
        val plan = MultiQuestScheduler.analyzePlan(listOf(qOverlap, qUrgent), nowMs = now)
        assertEquals(1, plan.conflicts.size)
        assertEquals(QuestConflictKind.INCOMPATIBLE_CONCURRENT_APPS, plan.conflicts.first().kind)
        assertEquals(1L, plan.plannedSlots.first().questId) // Urgent ranked #1

        val suggested = MultiQuestScheduler.suggestNonOverlappingSlots(listOf(qOverlap, qUrgent), startFromMs = now + 60_000L)
        assertEquals(2, suggested.size)
        val s1 = suggested[1L]!!
        val s2 = suggested[2L]!!
        assertTrue("Suggested slots must not overlap", s1.second < s2.first)
    }

    @Test
    fun questFailureAnalyzerDistinguishesConfirmedPossibleAndUnknownCauses() {
        val now = 1_750_000_000_000L
        val missingAppQuest = QuestEntity(
            id = 10L, title = "Missing Game", game = "Missing", requiredMin = 15,
            platform = QuestPlatform.ANDROID.name, packageName = "com.missing.app",
            expireAt = now + 86_400_000L, status = QuestStatus.DOING.name
        )
        val issuesMissing = QuestFailureAnalyzer.analyzeQuest(missingAppQuest, targetPackageInstalled = false, usageAccessGranted = true, observation = null, nowMs = now)
        assertTrue(issuesMissing.any { it.code == "QUEST_APP_MISSING" && it.certainty == CauseCertainty.CONFIRMED })

        val unknownStalled = QuestEntity(
            id = 11L, title = "Mystery Quest", game = "Test", requiredMin = 15,
            platform = QuestPlatform.ANDROID.name, packageName = "",
            expireAt = now + 86_400_000L, status = QuestStatus.UNKNOWN.name
        )
        val issuesUnknown = QuestFailureAnalyzer.analyzeQuest(unknownStalled, targetPackageInstalled = null, usageAccessGranted = true, observation = null, nowMs = now)
        assertEquals(1, issuesUnknown.size)
        assertEquals(CauseCertainty.UNKNOWN, issuesUnknown.first().certainty)
    }

    @Test
    fun questIntelligenceSummarizesRecommendsAndRoundTripsJsonAndCsv() {
        val now = 1_750_000_000_000L
        val q1 = QuestEntity(id = 1L, title = "Ending Soon", game = "Game1", requiredMin = 15, loggedSec = 300L, expireAt = now + 3L * 3_600_000L, status = QuestStatus.DOING.name, sourceKind = QuestSourceKind.MANUAL.name)
        val q2 = QuestEntity(id = 2L, title = "Already Done", game = "Game2", requiredMin = 20, loggedSec = 1200L, expireAt = now + 48L * 3_600_000L, status = QuestStatus.DONE.name)
        val q3 = QuestEntity(id = 3L, title = "Expired", game = "Game3", requiredMin = 15, loggedSec = 0L, expireAt = now - 3_600_000L, status = QuestStatus.TODO.name)

        val summary = QuestIntelligenceEngine.summarize(listOf(q1, q2, q3), emptyList(), nowMs = now)
        assertEquals(3, summary.totalQuests)
        assertEquals(1, summary.activeQuests)
        assertEquals(1, summary.confirmedCompleted)
        assertEquals(1, summary.expiredMissed)
        assertEquals(25L, summary.totalLoggedMinutes)
        assertEquals(1L, summary.recommendedNext?.questId)

        val exportedJson = QuestIntelligenceEngine.exportJson(listOf(q1, q2), nowMs = now)
        val imported = QuestIntelligenceEngine.importJson(exportedJson, nowMs = now).getOrThrow()
        assertEquals(2, imported.size)
        assertEquals("Ending Soon", imported.first().title)
        assertEquals(QuestSourceKind.IMPORTED.name, imported.first().sourceKind)

        val csv = QuestIntelligenceEngine.exportCsv(listOf(q1))
        assertTrue(csv.contains("id,title,game,platform"))
        assertTrue(csv.contains("\"Ending Soon\""))

        // Reject unsupported schema version
        assertTrue(QuestIntelligenceEngine.importJson("""{"schemaVersion":99,"quests":[{"title":"Bad"}]}""", now).isFailure)
    }

    @Test
    fun questIntelligenceNeutralizesCsvFormulaInjectionAndCapsImportedChecklists() {
        val now = 1_750_000_000_000L
        val formulaQuest = QuestEntity(
            id = 42L,
            title = "=HYPERLINK(\"https://evil.example\")",
            game = " +SUM(A1:A2)",
            requiredMin = 15,
            status = QuestStatus.TODO.name,
            notes = "@cmd"
        )
        val csv = QuestIntelligenceEngine.exportCsv(listOf(formulaQuest))
        assertTrue("Leading '=' must be neutralized", csv.contains("\"'=HYPERLINK(\"\"https://evil.example\"\")\""))
        assertTrue("Leading whitespace + '+' must be neutralized", csv.contains("\"' +SUM(A1:A2)\""))

        val oversizedSteps = (1..35).map { idx ->
            QuestRequirementStep(
                id = "step#$idx!bad",
                title = "Step $idx " + "x".repeat(200),
                kind = RequirementKind.CUSTOM_ACTION,
                durationMinutes = 9999,
                note = "n".repeat(400)
            )
        }
        val rawBundle = QuestIntelligenceEngine.exportJson(
            listOf(
                QuestEntity(
                    id = 1L,
                    title = "Bounded Import",
                    game = "Game",
                    checklistJson = QuestRequirementAnalyzer.encodeChecklist(oversizedSteps),
                    expireAt = now + 86_400_000L
                )
            ),
            nowMs = now
        )
        val imported = QuestIntelligenceEngine.importJson(rawBundle, nowMs = now).getOrThrow().single()
        val steps = QuestRequirementAnalyzer.decodeChecklist(imported.checklistJson)
        assertEquals(20, steps.size)
        assertTrue(steps.all { it.title.length <= 120 && it.note.length <= 240 && (it.durationMinutes ?: 1) <= 600 })
        assertFalse(steps.first().id.contains("#"))
    }

    @Test
    fun questTimerStatusResolverPreservesDoneClaimedAndNeverAutoMarksDone() {
        assertEquals(
            QuestStatus.DONE.name,
            phaindcrd.presenceforge.service.QuestTimerService.resolvePostTimerStatus(QuestStatus.DONE.name, 900L, 900L)
        )
        assertEquals(
            QuestStatus.CLAIMED.name,
            phaindcrd.presenceforge.service.QuestTimerService.resolvePostTimerStatus(QuestStatus.CLAIMED.name, 100L, 900L)
        )
        assertEquals(
            QuestStatus.NEEDS_ATTENTION.name,
            phaindcrd.presenceforge.service.QuestTimerService.resolvePostTimerStatus(QuestStatus.DOING.name, 900L, 900L)
        )
        assertEquals(
            QuestStatus.DOING.name,
            phaindcrd.presenceforge.service.QuestTimerService.resolvePostTimerStatus(QuestStatus.DOING.name, 450L, 900L)
        )
    }

    @Test
    fun migration4To5AddsAllSevenQuestColumnsWithSafeDefaults() {
        val migration = phaindcrd.presenceforge.data.db.PresenceForgeDatabase.MIGRATION_4_5
        assertEquals(4, migration.startVersion)
        assertEquals(5, migration.endVersion)

        val executedSql = mutableListOf<String>()
        val proxyDb = java.lang.reflect.Proxy.newProxyInstance(
            androidx.sqlite.db.SupportSQLiteDatabase::class.java.classLoader,
            arrayOf(androidx.sqlite.db.SupportSQLiteDatabase::class.java)
        ) { _, method, args ->
            if (method.name == "execSQL" && args != null && args.isNotEmpty()) {
                executedSql += args[0].toString()
            }
            null
        } as androidx.sqlite.db.SupportSQLiteDatabase

        migration.migrate(proxyDb)

        assertEquals(7, executedSql.size)
        val expectedColumns = listOf(
            "platform", "packageName", "sourceKind", "checklistJson",
            "scheduledStartAt", "scheduledEndAt", "lastObservationJson"
        )
        expectedColumns.forEach { col ->
            assertTrue(
                "Expected ALTER TABLE quests ADD COLUMN $col with NOT NULL DEFAULT",
                executedSql.any { it.contains("ALTER TABLE quests ADD COLUMN $col ") && it.contains("NOT NULL DEFAULT") }
            )
        }
    }
}
