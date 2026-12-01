package phaindcrd.presenceforge.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import phaindcrd.presenceforge.engine.DiscordSocialSdkEngine
import phaindcrd.presenceforge.engine.FakePresenceEngine
import phaindcrd.presenceforge.engine.PresenceEngine
import javax.inject.Qualifier
import javax.inject.Singleton

@Qualifier @Retention(AnnotationRetention.BINARY) annotation class RealEngine
@Qualifier @Retention(AnnotationRetention.BINARY) annotation class FakeEngine

@Module
@InstallIn(SingletonComponent::class)
object EngineModule {
    @Provides @Singleton @RealEngine fun provideRealPresenceEngine(): PresenceEngine = DiscordSocialSdkEngine()
    @Provides @Singleton @FakeEngine fun provideFakePresenceEngine(): PresenceEngine = FakePresenceEngine()
}
