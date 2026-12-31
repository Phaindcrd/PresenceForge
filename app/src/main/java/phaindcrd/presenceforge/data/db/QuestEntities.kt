package phaindcrd.presenceforge.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class QuestType(val label: String) { PLAY("Play"), WATCH("Watch"), OTHER("Other") }

enum class QuestPlatform(val label: String) {
    ANDROID("Android"),
    PC("PC / Desktop"),
    CONSOLE("Console"),
    ANY("Any Platform");

    companion object {
        fun fromKey(raw: String?): QuestPlatform =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: ANDROID
    }
}

enum class QuestSourceKind(val label: String) {
    MANUAL("Manual Entry"),
    IMPORTED("Structured Import"),
    LOCALLY_OBSERVED("Locally Observed");

    companion object {
        fun fromKey(raw: String?): QuestSourceKind =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: MANUAL
    }
}

enum class QuestStatus(val label: String) {
    TODO("Not Started"),
    DOING("In Progress"),
    NEEDS_ATTENTION("Needs Attention"),
    DONE("Completed"),
    CLAIMED("Claimed"),
    UNKNOWN("Unknown");

    fun next(): QuestStatus = when (this) {
        TODO -> DOING
        DOING -> NEEDS_ATTENTION
        NEEDS_ATTENTION -> DONE
        DONE -> CLAIMED
        CLAIMED -> TODO
        UNKNOWN -> TODO
    }

    companion object {
        fun fromKey(raw: String?): QuestStatus =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: UNKNOWN
    }
}

@Entity(tableName = "quests")
data class QuestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val game: String,
    val type: String = QuestType.PLAY.name,
    val requiredMin: Int = 15,
    val loggedSec: Long = 0L,
    val reward: String = "",
    val rewardOrbs: Int = 0,
    val startAt: Long = System.currentTimeMillis(),
    val expireAt: Long = System.currentTimeMillis() + 3L * 86_400_000L,
    val status: String = QuestStatus.TODO.name,
    val notes: String = "",
    val platform: String = QuestPlatform.ANDROID.name,
    val packageName: String = "",
    val sourceKind: String = QuestSourceKind.MANUAL.name,
    val checklistJson: String = "[]",
    val scheduledStartAt: Long = 0L,
    val scheduledEndAt: Long = 0L,
    val lastObservationJson: String = ""
)

@Entity(tableName = "orbs_ledger")
data class OrbsEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val note: String,
    val deltaOrbs: Int,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "shop_wishlist")
data class WishlistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val costOrbs: Int,
    val createdAt: Long = System.currentTimeMillis()
)
