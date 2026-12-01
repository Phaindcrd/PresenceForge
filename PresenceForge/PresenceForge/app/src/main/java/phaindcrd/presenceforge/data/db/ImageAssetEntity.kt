package phaindcrd.presenceforge.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "image_assets")
data class ImageAssetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val label: String,
    val value: String,
    val isExternalUrl: Boolean,
    val mimeType: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
