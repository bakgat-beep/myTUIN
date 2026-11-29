package com.mytuin.gardenplanner.data.database

import androidx.room.withTransaction
import com.mytuin.gardenplanner.domain.database.TransactionRunner
import javax.inject.Inject

class RoomTransactionRunner
    @Inject
    constructor(
        private val db: GardenDatabase,
    ) : TransactionRunner {
        override suspend fun <T> runInTransaction(block: suspend () -> T): T = db.withTransaction { block() }
    }
