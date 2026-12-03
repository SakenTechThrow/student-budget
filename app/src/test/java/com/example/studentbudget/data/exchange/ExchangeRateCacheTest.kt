package com.example.studentbudget.data.exchange

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import java.io.IOException
import java.math.BigDecimal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExchangeRateCacheTest {
    @get:Rule
    val directory = TemporaryFolder()

    private val usd = ExchangeRate(ExchangeCurrency.USD, BigDecimal("500.1200"), "2026-11-25")
    private val eur = ExchangeRate(ExchangeCurrency.EUR, BigDecimal("560.25"), "2026-11-24")

    @Test
    fun readsBothRatesAndDatesAfterReopeningTheStore() = runBlocking {
        withExchangeRateCache(directory.root) { it.save(listOf(usd, eur)) }

        assertEquals(listOf(usd, eur), withExchangeRateCache(directory.root) { it.read() })
    }

    @Test
    fun updatesOnlyTheReceivedCurrencyAndPreservesTheNewestDate() = runBlocking {
        val updatedUsd = usd.copy(kztPerUnit = BigDecimal("505"), date = "2026-11-26")
        withExchangeRateCache(directory.root) { cache ->
            cache.save(listOf(usd, eur))
            assertEquals(listOf(updatedUsd, eur), cache.save(listOf(updatedUsd)))
            assertEquals(listOf(updatedUsd, eur), cache.save(listOf(usd)))
        }
    }

    @Test
    fun keepsSavedRatesAndTheirDatesWhenReopenedOffline() = runBlocking {
        withExchangeRateCache(directory.root) { it.save(listOf(usd, eur)) }

        withExchangeRateCache(directory.root) { cache ->
            val repository = ExchangeRatesRepository(cache) { throw IOException("Offline") }
            val refresh = repository.refreshRates(repository.cachedRates())

            assertEquals(listOf(usd, eur), refresh.rates)
            assertTrue(refresh.updatedCurrencies.isEmpty())
            assertTrue(refresh.requestFailed)
        }
    }

    @Test
    fun retryPersistsBothRatesAfterTheConnectionReturns() = runBlocking {
        withExchangeRateCache(directory.root) { cache ->
            var connected = false
            val repository = ExchangeRatesRepository(cache) { base ->
                if (!connected) throw IOException("Offline")
                val rate = if (base == "USD") usd else eur
                listOf(FrankfurterRate(base, "KZT", rate.kztPerUnit, rate.date))
            }
            val unavailable = repository.refreshRates(emptyList())
            assertTrue(unavailable.requestFailed)
            assertTrue(unavailable.rates.isEmpty())

            connected = true
            val recovered = repository.refreshRates(repository.cachedRates())
            assertFalse(recovered.requestFailed)
            assertEquals(ExchangeCurrency.entries.toSet(), recovered.updatedCurrencies)
            assertEquals(listOf(usd, eur), repository.cachedRates())
        }
    }

    @Test
    fun combinesAUsdOnlyResponseWithSavedEur() = runBlocking {
        val updatedUsd = usd.copy(kztPerUnit = BigDecimal("509"), date = "2026-11-26")
        val fetchRates: suspend (String) -> List<FrankfurterRate> = { base ->
            if (base == "USD") {
                listOf(FrankfurterRate("USD", "KZT", updatedUsd.kztPerUnit, updatedUsd.date))
            } else {
                emptyList()
            }
        }
        withExchangeRateCache(directory.root) { cache ->
            cache.save(listOf(usd, eur))
            val repository = ExchangeRatesRepository(cache, fetchRates)
            val refresh = repository.refreshRates(cache.read())

            assertEquals(listOf(updatedUsd, eur), refresh.rates)
            assertEquals(setOf(ExchangeCurrency.USD), refresh.updatedCurrencies)
            assertEquals(listOf(updatedUsd, eur), cache.read())
            assertFalse(refresh.requestFailed)
            assertFalse(refresh.cacheWriteFailed)
        }
    }
}

internal suspend fun <T> withExchangeRateCache(
    directory: File,
    block: suspend (ExchangeRateCache) -> T
): T {
    val job = SupervisorJob()
    val store = PreferenceDataStoreFactory.create(
        scope = CoroutineScope(Dispatchers.IO + job),
        produceFile = { File(directory, "exchange_rates.preferences_pb") }
    )
    return try {
        block(ExchangeRateCache(store))
    } finally {
        job.cancelAndJoin()
    }
}
