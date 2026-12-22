package phaindcrd.presenceforge

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import org.junit.Assert.*
import org.junit.Test
import phaindcrd.presenceforge.domain.PublishedPresenceSource
import phaindcrd.presenceforge.domain.PublishedSourceKind
import phaindcrd.presenceforge.engine.*
import phaindcrd.presenceforge.service.PresencePhase
import phaindcrd.presenceforge.service.PresenceSessionController
import phaindcrd.presenceforge.service.UserLookupState

@OptIn(ExperimentalCoroutinesApi::class)
class PresenceSessionControllerTest {

    private class ControlledFakeEngine(
        var publishDelayMs: Long = 0L,
        var failRemaining: Int = 0,
        var retryableFailures: Boolean = true
    ) : PresenceEngine {
        private val _state = MutableStateFlow<EngineState>(EngineState.Uninitialized)
        override val state: StateFlow<EngineState> = _state

        var initCount = 0
        var publishCount = 0
        var clearCount = 0
        var lastPublished: ActivityModel? = null
        var connectedUser: ConnectedDiscordUser? = null

        override suspend fun init(appId: Long) {
            initCount++
            _state.value = EngineState.Ready(appId)
        }

        override suspend fun publish(a: ActivityModel): EngineResult {
            publishCount++
            if (publishDelayMs > 0L) delay(publishDelayMs)
            if (failRemaining > 0) {
                failRemaining--
                _state.value = EngineState.Error("Transient RPC failure", EngineErrorKind.RPC_TIMEOUT_OR_DISCONNECTED, retryableFailures)
                return EngineResult.Failure("Transient RPC failure", kind = EngineErrorKind.RPC_TIMEOUT_OR_DISCONNECTED, retryable = retryableFailures)
            }
            lastPublished = a
            _state.value = EngineState.Live(123456789012345678L, a)
            return EngineResult.Success("OK")
        }

        override suspend fun clear(): EngineResult {
            clearCount++
            lastPublished = null
            _state.value = EngineState.Ready(123456789012345678L)
            return EngineResult.Success("Cleared")
        }

        override suspend fun fetchConnectedUser(): ConnectedDiscordUser? = connectedUser
    }

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val validAppId = 123456789012345678L

    @Test
    fun rapidToggleOnOffOnCancelsStaleAndEndsPublished() = runTest {
        val engine = ControlledFakeEngine(publishDelayMs = 200L)
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { validAppId },
            isDiscordInstalled = { true }
        )
        val act1 = ActivityModel(name = "First")
        val act2 = ActivityModel(name = "Second")

        controller.requestPublish(act1)
        advanceTimeBy(50L)
        controller.requestClear()
        advanceTimeBy(50L)
        controller.requestPublish(act2)
        advanceUntilIdle()

        assertEquals(PresencePhase.PUBLISHED, controller.state.value.phase)
        assertTrue(controller.state.value.requestedEnabled)
        assertEquals("Second", controller.state.value.activeActivity?.name)
        assertEquals("Second", engine.lastPublished?.name)
    }

    @Test
    fun turningOffWhilePublishingCancelsAndClears() = runTest {
        val engine = ControlledFakeEngine(publishDelayMs = 500L)
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { validAppId },
            isDiscordInstalled = { true }
        )

        controller.requestPublish(ActivityModel(name = "Slow"))
        advanceTimeBy(100L)
        assertEquals(PresencePhase.PUBLISHING, controller.state.value.phase)

        controller.requestClear()
        advanceUntilIdle()

        assertEquals(PresencePhase.DISABLED, controller.state.value.phase)
        assertFalse(controller.state.value.requestedEnabled)
        assertTrue(engine.clearCount >= 1)
    }

    @Test
    fun transientFailureRecoversWithinBoundedRetries() = runTest {
        val engine = ControlledFakeEngine(failRemaining = 2, retryableFailures = true)
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { validAppId },
            isDiscordInstalled = { true },
            maxRetries = 3,
            baseBackoffMs = 100L,
            maxBackoffMs = 500L
        )

        controller.requestPublish(ActivityModel(name = "RetryMe"))
        advanceUntilIdle()

        assertEquals(PresencePhase.PUBLISHED, controller.state.value.phase)
        assertEquals(3, engine.publishCount)
    }

    @Test
    fun permanentFailureStopsAtMaxRetries() = runTest {
        val engine = ControlledFakeEngine(failRemaining = 10, retryableFailures = true)
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { validAppId },
            isDiscordInstalled = { true },
            maxRetries = 2,
            baseBackoffMs = 50L,
            maxBackoffMs = 200L
        )

        controller.requestPublish(ActivityModel(name = "AlwaysFails"))
        advanceUntilIdle()

        assertEquals(PresencePhase.ERROR, controller.state.value.phase)
        assertFalse(controller.state.value.requestedEnabled)
        assertEquals(3, engine.publishCount) // initial + 2 retries
    }

    @Test
    fun invalidAppIdFailsWithoutCallingEngine() = runTest {
        val engine = ControlledFakeEngine()
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { 0L },
            isDiscordInstalled = { true }
        )

        controller.requestPublish(ActivityModel(name = "NoAppId"))
        advanceUntilIdle()

        assertEquals(PresencePhase.ERROR, controller.state.value.phase)
        assertEquals(EngineErrorKind.INVALID_APP_ID, controller.state.value.errorKind)
        assertEquals(0, engine.publishCount)
    }

    @Test
    fun syncIfNeededSkipsDuplicateWhenAlreadyPublished() = runTest {
        val engine = ControlledFakeEngine()
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { validAppId },
            isDiscordInstalled = { true }
        )

        controller.requestPublish(ActivityModel(name = "Same"))
        advanceUntilIdle()
        assertEquals(1, engine.publishCount)

        controller.syncIfNeeded()
        advanceUntilIdle()
        assertEquals(1, engine.publishCount)
    }

    @Test
    fun syncIfNeededRepublishesWhenAppIdChanges() = runTest {
        val engine = ControlledFakeEngine()
        var currentAppId = validAppId
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { currentAppId },
            isDiscordInstalled = { true }
        )

        controller.requestPublish(ActivityModel(name = "SwitchApp"))
        advanceUntilIdle()
        assertEquals(1, engine.publishCount)

        currentAppId = 987654321098765432L
        controller.syncIfNeeded()
        advanceUntilIdle()
        assertEquals(2, engine.publishCount)
    }

    @Test
    fun requestClearFromDisabledStillEmitsDisabledStateCleanly() = runTest {
        val engine = ControlledFakeEngine()
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { validAppId },
            isDiscordInstalled = { true }
        )

        controller.requestClear()
        advanceUntilIdle()
        assertEquals(PresencePhase.DISABLED, controller.state.value.phase)
        assertFalse(controller.state.value.requestedEnabled)
        assertNull(controller.state.value.publishedSource)
    }

    @Test
    fun tracksPublishedSourceAndKeepsVerifiedUserSteadyAcrossRapidUpdates() = runTest {
        val engine = ControlledFakeEngine().apply {
            connectedUser = ConnectedDiscordUser(displayName = "Phai", username = "phaindcrd")
        }
        val observedUsersDuringPublishing = mutableListOf<ConnectedDiscordUser?>()
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { validAppId },
            isDiscordInstalled = { true },
            onStateChanged = { st ->
                if (st.phase == PresencePhase.PUBLISHING) {
                    observedUsersDuringPublishing += st.connectedUser
                }
            },
            nowMsProvider = { 10_000L }
        )

        val presetSource = PublishedPresenceSource(PublishedSourceKind.PRESET, "Coding", presetId = 42L)
        controller.requestPublish(ActivityModel(name = "Coding"), source = presetSource)
        advanceUntilIdle()
        assertEquals(PresencePhase.PUBLISHED, controller.state.value.phase)
        assertEquals(presetSource, controller.state.value.publishedSource)
        assertEquals("Phai (@phaindcrd)", controller.state.value.connectedUser?.formattedLabel)
        assertEquals(UserLookupState.LOADED, controller.state.value.userLookupState)

        // Rapid second publish keeps verified user attached during PUBLISHING (no flicker)
        val ruleSource = PublishedPresenceSource(PublishedSourceKind.AUTOMATION_RULE, "Music", presetId = 7L, ruleId = 3L, ruleTitle = "Headphones")
        controller.requestPublish(ActivityModel(name = "Music"), source = ruleSource)
        advanceUntilIdle()
        assertEquals(ruleSource, controller.state.value.publishedSource)
        assertEquals("Phai (@phaindcrd)", observedUsersDuringPublishing.last()?.formattedLabel)

        controller.requestPause()
        advanceUntilIdle()
        assertEquals(PresencePhase.PAUSED, controller.state.value.phase)
        assertNull(controller.state.value.publishedSource)
    }

    @Test
    fun refreshConnectedUserRecoversFromUnavailableWithoutClearingPresence() = runTest {
        val engine = ControlledFakeEngine().apply { connectedUser = null }
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { validAppId },
            isDiscordInstalled = { true }
        )

        controller.requestPublish(ActivityModel(name = "Gaming"))
        advanceUntilIdle()
        assertEquals(PresencePhase.PUBLISHED, controller.state.value.phase)
        assertEquals(UserLookupState.UNAVAILABLE, controller.state.value.userLookupState)
        assertNull(controller.state.value.connectedUser)

        // Discord IPC becomes ready later; refresh recovers identity without re-publishing
        engine.connectedUser = ConnectedDiscordUser(displayName = "Recovered", username = "rec")
        controller.refreshConnectedUser()
        advanceUntilIdle()
        assertEquals(PresencePhase.PUBLISHED, controller.state.value.phase)
        assertEquals(1, engine.publishCount)
        assertEquals(UserLookupState.LOADED, controller.state.value.userLookupState)
        assertEquals("Recovered (@rec)", controller.state.value.connectedUser?.formattedLabel)
    }
}
