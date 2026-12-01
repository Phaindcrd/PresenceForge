package phaindcrd.presenceforge.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class QuestType(val label: String) { PLAY("Play"), WATCH("Watch"), OTHER("Other") }

enum class QuestStatus(val label: String) {
    TODO("To Do"), DOING("Doing"), DONE("Done"), CLAIMED("Claimed");
    fun next(): QuestStatus = entries[(ordinal + 1) % entries.size]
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
    val notes: String = ""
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
