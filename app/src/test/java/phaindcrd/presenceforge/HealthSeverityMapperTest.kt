package phaindcrd.presenceforge

import org.junit.Assert.assertEquals
import org.junit.Test
import phaindcrd.presenceforge.service.KeeperPublishStatus
import phaindcrd.presenceforge.ui.settings.HealthSeverity
import phaindcrd.presenceforge.ui.settings.HealthSeverityMapper

class HealthSeverityMapperTest {

    @Test
    fun batteryOptimizedUsesWarningNotError() {
        assertEquals(HealthSeverity.WARNING, HealthSeverityMapper.forBatteryOptimization(false))
        assertEquals(HealthSeverity.SUCCESS, HealthSeverityMapper.forBatteryOptimization(true))
        assertEquals(HealthSeverity.NEUTRAL, HealthSeverityMapper.forBatteryOptimization(null))
    }

    @Test
    fun keeperStatusMapsSemantically() {
        assertEquals(HealthSeverity.NEUTRAL, HealthSeverityMapper.forKeeperStatus(KeeperPublishStatus.OFF))
        assertEquals(HealthSeverity.SUCCESS, HealthSeverityMapper.forKeeperStatus(KeeperPublishStatus.LIVE))
        assertEquals(HealthSeverity.ERROR, HealthSeverityMapper.forKeeperStatus(KeeperPublishStatus.ERROR))
        assertEquals(HealthSeverity.WARNING, HealthSeverityMapper.forKeeperStatus(KeeperPublishStatus.CONNECTING))
        assertEquals(HealthSeverity.WARNING, HealthSeverityMapper.forKeeperStatus(KeeperPublishStatus.PAUSED))
    }
}
