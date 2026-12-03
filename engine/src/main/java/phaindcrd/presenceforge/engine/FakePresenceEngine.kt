package phaindcrd.presenceforge.engine

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FakePresenceEngine : PresenceEngine {
    private val _state = MutableStateFlow<EngineState>(EngineState.Uninitialized)
    override val state: StateFlow<EngineState> = _state.asStateFlow()
    private var appId: Long = 0L

    override suspend fun init(appId: Long) {
        delay(60)
        if (appId <= 0L) {
            _state.value = EngineState.Error("Invalid Application ID", EngineErrorKind.INVALID_APP_ID)
            return
        }
        this.appId = appId
        _state.value = EngineState.Ready(appId)
    }

    override suspend fun publish(a: ActivityModel): EngineResult {
        if (appId <= 0L) return EngineResult.Failure("Fake engine not initialized", kind = EngineErrorKind.INVALID_APP_ID)
        _state.value = EngineState.Publishing(appId)
        delay(100)
        _state.value = EngineState.Live(appId, a)
        return EngineResult.Success("Simulated publish OK (${a.type.label})")
    }

    override suspend fun clear(): EngineResult {
        delay(60)
        if (appId > 0L) _state.value = EngineState.Ready(appId) else _state.value = EngineState.Uninitialized
        return EngineResult.Success("Simulated presence cleared")
    }
}
