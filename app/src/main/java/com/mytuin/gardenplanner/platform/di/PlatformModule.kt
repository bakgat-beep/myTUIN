package com.mytuin.gardenplanner.platform.di

import com.mytuin.gardenplanner.domain.files.FileAccess
import com.mytuin.gardenplanner.domain.identifiers.IdGenerator
import com.mytuin.gardenplanner.domain.reminders.ReminderNotifier
import com.mytuin.gardenplanner.domain.reminders.ReminderScheduler
import com.mytuin.gardenplanner.domain.time.Clock
import com.mytuin.gardenplanner.platform.files.AndroidFileAccess
import com.mytuin.gardenplanner.platform.identifiers.UuidIdGenerator
import com.mytuin.gardenplanner.platform.network.SharedHttpClient
import com.mytuin.gardenplanner.platform.notifications.AndroidReminderNotifier
import com.mytuin.gardenplanner.platform.notifications.WorkManagerReminderScheduler
import com.mytuin.gardenplanner.platform.time.SystemClock
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton
import okhttp3.OkHttpClient

/**
 * Binds platform-service interfaces to their implementations.
 *
 * Colocated with the implementations it provides (A29=C).
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class PlatformModule {
    @Binds
    @Singleton
    abstract fun bindIdGenerator(impl: UuidIdGenerator): IdGenerator

    @Binds
    @Singleton
    abstract fun bindClock(impl: SystemClock): Clock

    @Binds
    @Singleton
    abstract fun bindFileAccess(impl: AndroidFileAccess): FileAccess

    @Binds
    @Singleton
    abstract fun bindReminderNotifier(impl: AndroidReminderNotifier): ReminderNotifier

    @Binds
    @Singleton
    abstract fun bindReminderScheduler(impl: WorkManagerReminderScheduler): ReminderScheduler

    companion object {
        @Provides
        @Singleton
        fun provideOkHttpClient(): OkHttpClient = SharedHttpClient.weatherClient
    }
}
