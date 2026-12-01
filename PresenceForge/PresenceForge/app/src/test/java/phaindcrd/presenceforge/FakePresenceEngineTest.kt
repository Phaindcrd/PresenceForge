package phaindcrd.presenceforge

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertTrue
import org.junit.Test
import phaindcrd.presenceforge.engine.*

class FakePresenceEngineTest {
    @Test fun initPublishClearLifecycle() = runTest {
        val e = FakePresenceEngine()
        assertTrue(e.state.value is EngineState.Uninitialized)
        e.init(123456789L)
        assertTrue(e.state.value is EngineState.Ready)
        assertTrue(e.publish(ActivityModel(name = "Test")) is EngineResult.Success)
        assertTrue(e.state.value is EngineState.Live)
        assertTrue(e.clear() is EngineResult.Success)
        assertTrue(e.state.value is EngineState.Ready)
    }
}
