package com.example.studentbudget.data.exchange

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import java.math.BigDecimal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        withCache { it.save(listOf(usd, eur)) }

        assertEquals(listOf(usd, eur), withCache { it.read() })
    }

    @Test
    fun updatesOnlyTheReceivedCurrencyAndPreservesTheNewestDate() = runBlocking {
        val updatedUsd = usd.copy(kztPerUnit = BigDecimal("505"), date = "2026-11-26")
        withCache { cache ->
            cache.save(listOf(usd, eur))
            assertEquals(listOf(updatedUsd, eur), cache.save(listOf(updatedUsd)))
            assertEquals(listOf(updatedUsd, eur), cache.save(listOf(usd)))
        }
    }

    @Test
    fun combinesAUsdOnlyResponseWithSavedEur() = runBlocking {
        val updatedUsd = usd.copy(kztPerUnit = BigDecimal("509"), date = "2026-11-26")
        val repository = ExchangeRatesRepository { base ->
            if (base == "USD") {
                listOf(FrankfurterRate("USD", "KZT", updatedUsd.kztPerUnit, updatedUsd.date))
            } else {
                emptyList()
            }
        }
        withCache { cache ->
            cache.save(listOf(usd, eur))
            val refresh = repository.refreshRates(cache, cache.read())

            assertEquals(listOf(updatedUsd, eur), refresh.rates)
            assertEquals(setOf(ExchangeCurrency.USD), refresh.updatedCurrencies)
            assertEquals(listOf(updatedUsd, eur), cache.read())
            assertFalse(refresh.requestFailed)
            assertFalse(refresh.cacheWriteFailed)
        }
    }

    private suspend fun <T> withCache(block: suspend (ExchangeRateCache) -> T): T {
        val job = SupervisorJob()
        val store = PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job),
            produceFile = { File(directory.root, "exchange_rates.preferences_pb") }
        )
        return try {
            block(ExchangeRateCache(store))
        } finally {
            job.cancelAndJoin()
        }
    }
}
