package com.mytuin.gardenplanner.data.repositories

import com.mytuin.gardenplanner.domain.repository.MediaAttachmentRepository
import com.mytuin.gardenplanner.domain.repository.WeatherCacheRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class MediaAndWeatherRepositoryModule {
    @Binds
    @Singleton
    abstract fun bindMediaAttachmentRepository(impl: MediaAttachmentRepositoryImpl): MediaAttachmentRepository

    @Binds
    @Singleton
    abstract fun bindWeatherCacheRepository(impl: WeatherCacheRepositoryImpl): WeatherCacheRepository
}
