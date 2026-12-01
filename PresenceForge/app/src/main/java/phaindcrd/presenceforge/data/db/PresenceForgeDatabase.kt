package phaindcrd.presenceforge.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        PresetEntity::class,
        ImageAssetEntity::class,
        AutomationRuleEntity::class,
        QuestEntity::class,
        OrbsEntryEntity::class,
        WishlistItemEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class PresenceForgeDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao
    abstract fun imageAssetDao(): ImageAssetDao
    abstract fun automationRuleDao(): AutomationRuleDao
    abstract fun questDao(): QuestDao
    abstract fun orbsDao(): OrbsDao
    abstract fun wishlistDao(): WishlistDao
}
