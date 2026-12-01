package phaindcrd.presenceforge.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ImageAssetDao {
    @Query("SELECT * FROM image_assets ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ImageAssetEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(asset: ImageAssetEntity): Long

    @Query("DELETE FROM image_assets WHERE id = :id")
    suspend fun deleteById(id: Long)
}
