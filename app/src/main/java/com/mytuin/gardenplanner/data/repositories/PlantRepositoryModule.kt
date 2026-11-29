package com.mytuin.gardenplanner.data.repositories

import com.mytuin.gardenplanner.domain.repository.PlantKnowledgeWriteRepository
import com.mytuin.gardenplanner.domain.repository.PlantRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Binds PlantRepository and PlantKnowledgeWriteRepository to Room-backed implementations.
 * Colocated with the implementation (A29=C).
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class PlantRepositoryModule {
    @Binds
    @Singleton
    abstract fun bindPlantRepository(impl: PlantRepositoryImpl): PlantRepository

    @Binds
    @Singleton
    abstract fun bindPlantKnowledgeWriteRepository(impl: PlantKnowledgeWriteRepositoryImpl): PlantKnowledgeWriteRepository
}
