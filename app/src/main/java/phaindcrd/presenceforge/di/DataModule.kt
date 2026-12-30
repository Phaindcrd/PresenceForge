package phaindcrd.presenceforge.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import phaindcrd.presenceforge.data.db.*
import phaindcrd.presenceforge.data.prefs.AppPreferences
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides @Singleton
    fun provideDatabase(@ApplicationContext context: Context): PresenceForgeDatabase =
        Room.databaseBuilder(context, PresenceForgeDatabase::class.java, "presenceforge.db")
            .addMigrations(PresenceForgeDatabase.MIGRATION_4_5)
            .fallbackToDestructiveMigrationFrom(1, 2, 3)
            .build()

    @Provides fun providePresetDao(db: PresenceForgeDatabase): PresetDao = db.presetDao()
    @Provides fun provideImageAssetDao(db: PresenceForgeDatabase): ImageAssetDao = db.imageAssetDao()
    @Provides fun provideAutomationRuleDao(db: PresenceForgeDatabase): AutomationRuleDao = db.automationRuleDao()
    @Provides fun provideQuestDao(db: PresenceForgeDatabase): QuestDao = db.questDao()
    @Provides fun provideOrbsDao(db: PresenceForgeDatabase): OrbsDao = db.orbsDao()
    @Provides fun provideWishlistDao(db: PresenceForgeDatabase): WishlistDao = db.wishlistDao()

    @Provides @Singleton
    fun provideAppPreferences(@ApplicationContext context: Context): AppPreferences = AppPreferences(context)

    @Provides @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }
}
