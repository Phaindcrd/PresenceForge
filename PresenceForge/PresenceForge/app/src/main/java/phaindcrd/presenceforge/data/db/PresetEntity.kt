package phaindcrd.presenceforge.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val folder: String = "General",
    val tagsJson: String = "[]",
    val activityJson: String,
    val favorite: Boolean = false,
    val createdAt: Long,
    val updatedAt: Long
)
