package com.mytuin.gardenplanner.domain.database

/**
 * Domain-layer transaction boundary for multi-step repository writes.
 */
interface TransactionRunner {
    suspend fun <T> runInTransaction(block: suspend () -> T): T
}
