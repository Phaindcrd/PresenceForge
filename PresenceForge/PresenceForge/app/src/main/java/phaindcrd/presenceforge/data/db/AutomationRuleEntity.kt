package phaindcrd.presenceforge.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TriggerType(val label: String) {
    TIME_SCHEDULE("Time Schedule"),
    CHARGING("Charging"),
    AUDIO_OUTPUT("Headphones / Bluetooth"),
    FOREGROUND_APP("Foreground App (Opt-in)"),
    MEDIA_PLAYING("Media Playing (Opt-in)")
}

@Entity(tableName = "automation_rules")
data class AutomationRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val triggerType: String,
    val triggerParam: String,
    val presetId: Long,
    val priority: Int = 10,
    val enabled: Boolean = true
)
