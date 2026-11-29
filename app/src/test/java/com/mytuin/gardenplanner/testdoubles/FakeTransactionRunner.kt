package com.mytuin.gardenplanner.testdoubles

import com.mytuin.gardenplanner.domain.database.TransactionRunner

class FakeTransactionRunner : TransactionRunner {
    override suspend fun <T> runInTransaction(block: suspend () -> T): T = block()
}
