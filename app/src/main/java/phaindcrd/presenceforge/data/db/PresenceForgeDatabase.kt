package phaindcrd.presenceforge.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        PresetEntity::class,
        ImageAssetEntity::class,
        AutomationRuleEntity::class,
        QuestEntity::class,
        OrbsEntryEntity::class,
        WishlistItemEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class PresenceForgeDatabase : RoomDatabase() {
    abstract fun presetDao(): PresetDao
    abstract fun imageAssetDao(): ImageAssetDao
    abstract fun automationRuleDao(): AutomationRuleDao
    abstract fun questDao(): QuestDao
    abstract fun orbsDao(): OrbsDao
    abstract fun wishlistDao(): WishlistDao

    companion object {
        /**
         * Lossless v4 -> v5 migration adding Quest platform, packageName, sourceKind,
         * structured checklist JSON, schedule window, and observation metadata with safe defaults.
         */
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE quests ADD COLUMN platform TEXT NOT NULL DEFAULT 'ANDROID'")
                db.execSQL("ALTER TABLE quests ADD COLUMN packageName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE quests ADD COLUMN sourceKind TEXT NOT NULL DEFAULT 'MANUAL'")
                db.execSQL("ALTER TABLE quests ADD COLUMN checklistJson TEXT NOT NULL DEFAULT '[]'")
                db.execSQL("ALTER TABLE quests ADD COLUMN scheduledStartAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE quests ADD COLUMN scheduledEndAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE quests ADD COLUMN lastObservationJson TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
