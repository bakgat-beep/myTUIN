package com.mytuin.gardenplanner.data.repositories

import android.content.Context
import android.content.res.AssetManager
import androidx.test.core.app.ApplicationProvider
import io.mockk.every
import io.mockk.mockk
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30])
class JsonAssetCountryRepositoryTest {
    @Test
    fun getCountries_readsBundledAssetAndReturnsCachedList() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val repository = JsonAssetCountryRepository(context)

            val first = repository.getCountries()
            val second = repository.getCountries()

            assertTrue(first.isNotEmpty())
            assertSame(first, second)
        }

    @Test
    fun getCountries_concurrentCallersOnlyOpenAssetOnce() =
        runBlocking {
            val openCount = AtomicInteger(0)
            val payload = """[{"code":"NL","name":"Netherlands"},{"code":"US","name":"United States"}]"""
            val assetManager = mockk<AssetManager>()
            every { assetManager.open("countries.json") } answers {
                openCount.incrementAndGet()
                Thread.sleep(25)
                payload.byteInputStream()
            }
            val context = mockk<Context>()
            every { context.assets } returns assetManager

            val repository = JsonAssetCountryRepository(context)
            val results =
                (1..8)
                    .map { async(Dispatchers.Default) { repository.getCountries() } }
                    .awaitAll()

            assertEquals(1, openCount.get())
            val first = results.first()
            assertEquals(2, first.size)
            assertEquals("NL", first.first().code)
            results.forEach { assertSame(first, it) }
        }
}
