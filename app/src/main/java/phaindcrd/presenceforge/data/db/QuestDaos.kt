package phaindcrd.presenceforge.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface QuestDao {
    @Query("SELECT * FROM quests ORDER BY expireAt ASC")
    fun observeAll(): Flow<List<QuestEntity>>

    @Query("SELECT * FROM quests WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): QuestEntity?

    @Query("SELECT * FROM quests WHERE status IN ('TODO', 'DOING') AND expireAt BETWEEN :now AND :cutoff ORDER BY expireAt ASC")
    suspend fun getExpiringSoon(now: Long, cutoff: Long): List<QuestEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(quest: QuestEntity): Long

    @Query("UPDATE quests SET loggedSec = :loggedSec, status = :status WHERE id = :id")
    suspend fun updateProgress(id: Long, loggedSec: Long, status: String)

    @Query("UPDATE quests SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("UPDATE quests SET checklistJson = :checklistJson WHERE id = :id")
    suspend fun updateChecklist(id: Long, checklistJson: String)

    @Query("UPDATE quests SET scheduledStartAt = :startAt, scheduledEndAt = :endAt WHERE id = :id")
    suspend fun updateSchedule(id: Long, startAt: Long, endAt: Long)

    @Query("UPDATE quests SET lastObservationJson = :observationJson WHERE id = :id")
    suspend fun updateObservation(id: Long, observationJson: String)

    @Query("DELETE FROM quests WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM quests")
    suspend fun deleteAll()
}

@Dao
interface OrbsDao {
    @Query("SELECT * FROM orbs_ledger ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<OrbsEntryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entry: OrbsEntryEntity): Long

    @Query("DELETE FROM orbs_ledger WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM orbs_ledger")
    suspend fun deleteAll()
}

@Dao
interface WishlistDao {
    @Query("SELECT * FROM shop_wishlist ORDER BY costOrbs ASC")
    fun observeAll(): Flow<List<WishlistItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: WishlistItemEntity): Long

    @Query("DELETE FROM shop_wishlist WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM shop_wishlist")
    suspend fun deleteAll()
}
