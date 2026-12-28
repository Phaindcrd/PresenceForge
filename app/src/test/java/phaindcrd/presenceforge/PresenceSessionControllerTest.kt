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

    @Test
    fun postPublishUserLookupRetriesOnceWhenDiscordIpcWarmsUp() = runTest {
        var lookupCalls = 0
        val engine = object : PresenceEngine {
            private val _state = MutableStateFlow<EngineState>(EngineState.Uninitialized)
            override val state: StateFlow<EngineState> = _state
            override suspend fun init(appId: Long) { _state.value = EngineState.Ready(appId) }
            override suspend fun publish(a: ActivityModel): EngineResult {
                _state.value = EngineState.Live(validAppId, a)
                return EngineResult.Success("OK")
            }
            override suspend fun clear(): EngineResult = EngineResult.Success("Cleared")
            override suspend fun fetchConnectedUser(): ConnectedDiscordUser? {
                lookupCalls++
                return if (lookupCalls == 1) null else ConnectedDiscordUser("Kaguya Hime", "kaguya", "9999000011112222")
            }
        }
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { validAppId },
            isDiscordInstalled = { true },
            userLookupRetryDelayMs = 250L
        )

        controller.requestPublish(ActivityModel(name = "Cosmic"))
        advanceUntilIdle()
        assertEquals(2, lookupCalls)
        assertEquals(UserLookupState.LOADED, controller.state.value.userLookupState)
        assertEquals("Kaguya Hime (@kaguya)", controller.state.value.connectedUser?.formattedLabel)
        assertEquals("ID 9999…2222", controller.state.value.connectedUser?.shortIdLabel)
    }

    @Test
    fun silentAccountRefreshDetectsAccountSwitchOnlyAfterCooldownWithoutFlicker() = runTest {
        var nowMs = 10_000L
        val engine = ControlledFakeEngine().apply {
            connectedUser = ConnectedDiscordUser(displayName = "AccountOne", username = "one")
        }
        val observedStates = mutableListOf<UserLookupState>()
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { validAppId },
            isDiscordInstalled = { true },
            nowMsProvider = { nowMs },
            onStateChanged = { observedStates += it.userLookupState }
        )

        controller.requestPublish(ActivityModel(name = "LiveRP"))
        advanceUntilIdle()
        assertEquals("AccountOne (@one)", controller.state.value.connectedUser?.formattedLabel)

        // Within 15s cooldown: silent refresh skips IPC
        engine.connectedUser = ConnectedDiscordUser(displayName = "AccountTwo", username = "two")
        nowMs += 5_000L
        controller.refreshConnectedUser(silentIfFresh = true)
        advanceUntilIdle()
        assertEquals("AccountOne (@one)", controller.state.value.connectedUser?.formattedLabel)

        // Past 15s cooldown: silent refresh detects switched Discord account without flashing LOADING
        observedStates.clear()
        nowMs += PresenceSessionController.ACCOUNT_SWITCH_CHECK_TTL_MS
        controller.refreshConnectedUser(silentIfFresh = true)
        advanceUntilIdle()
        assertEquals("AccountTwo (@two)", controller.state.value.connectedUser?.formattedLabel)
        assertFalse("Silent refresh should not flash LOADING over a verified account", UserLookupState.LOADING in observedStates)
    }

    @Test
    fun gatewayTokenAuthenticatesBeforePublishAndFallsBackCleanlyOnFailure() = runTest {
        val calls = mutableListOf<String>()
        val notes = mutableListOf<String>()
        var failGateway = false
        val engine = object : PresenceEngine {
            private val _state = MutableStateFlow<EngineState>(EngineState.Uninitialized)
            override val state: StateFlow<EngineState> = _state
            override suspend fun init(appId: Long) {
                calls += "init:$appId"
                _state.value = EngineState.Ready(appId)
            }
            override suspend fun connectWithToken(appId: Long, accessToken: String): EngineResult {
                calls += "connect:$appId:$accessToken"
                return if (failGateway) {
                    EngineResult.Failure("Gateway rejected", kind = EngineErrorKind.SDK_ERROR)
                } else {
                    EngineResult.Success("Gateway ready")
                }
            }
            override suspend fun publish(a: ActivityModel): EngineResult {
                calls += "publish:${a.name}"
                _state.value = EngineState.Live(validAppId, a)
                return EngineResult.Success("OK")
            }
            override suspend fun clear(): EngineResult = EngineResult.Success("Cleared")
            override suspend fun fetchConnectedUser(): ConnectedDiscordUser =
                ConnectedDiscordUser("Gateway User", "gw_user", "1111222233334444")
        }

        // Even when Discord Android app is not locally installed, authenticated gateway token allows publishing
        val controller = PresenceSessionController(
            scope = this,
            json = json,
            engineProvider = { engine to true },
            appIdProvider = { validAppId },
            isDiscordInstalled = { false },
            gatewayTokenProvider = { "tok_presence_123" },
            onGatewayNote = { notes += it }
        )

        controller.requestPublish(ActivityModel(name = "GatewayRP"))
        advanceUntilIdle()
        assertEquals(PresencePhase.PUBLISHED, controller.state.value.phase)
        assertEquals(listOf("init:$validAppId", "connect:$validAppId:tok_presence_123", "publish:GatewayRP"), calls)
        assertEquals("Gateway User (@gw_user)", controller.state.value.connectedUser?.formattedLabel)
        assertTrue(notes.any { it.contains("ready", ignoreCase = true) })

        // Subsequent non-forced live edit reuses the active gateway connection (fast update path)
        calls.clear()
        controller.requestPublish(ActivityModel(name = "GatewayRP v2"), force = false)
        advanceUntilIdle()
        assertEquals(PresencePhase.PUBLISHED, controller.state.value.phase)
        assertEquals(listOf("publish:GatewayRP v2"), calls)

        // When forced re-publish runs and gateway connect fails, publish still runs cleanly (local RPC fallback)
        calls.clear()
        notes.clear()
        failGateway = true
        controller.requestPublish(ActivityModel(name = "FallbackRP"), force = true)
        advanceUntilIdle()
        assertEquals(PresencePhase.PUBLISHED, controller.state.value.phase)
        assertEquals(listOf("connect:$validAppId:tok_presence_123", "publish:FallbackRP"), calls)
        assertTrue(notes.any { it.contains("fallback", ignoreCase = true) })
    }
}
