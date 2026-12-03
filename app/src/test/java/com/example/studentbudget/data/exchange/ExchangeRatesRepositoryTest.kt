package com.example.studentbudget.data.exchange

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import java.io.IOException
import java.math.BigDecimal
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExchangeRatesRepositoryTest {
    @get:Rule
    val directory = TemporaryFolder()

    @Test
    fun mapsBothRatesFromJsonAndKeepsEachDate() = runBlocking {
        val result = refresh { base ->
            when (base) {
                "USD" -> decode("""[{"base":"USD","quote":"KZT","rate":500.12,"date":"2026-11-25"}]""")
                "EUR" -> decode("""[{"base":"EUR","quote":"KZT","rate":560.45,"date":"2026-11-24"}]""")
                else -> error("Unexpected base currency: $base")
            }
        }

        assertEquals(
            listOf(
                ExchangeRate(ExchangeCurrency.USD, BigDecimal("500.12"), "2026-11-25"),
                ExchangeRate(ExchangeCurrency.EUR, BigDecimal("560.45"), "2026-11-24")
            ),
            result.rates
        )
    }

    @Test
    fun returnsTheAvailableCurrencyWhenTheOtherResponseIsEmpty() = runBlocking {
        val result = refresh { base ->
            if (base == "EUR") {
                decode("""[{"base":"EUR","quote":"KZT","rate":560,"date":"2026-11-25"}]""")
            } else {
                decode("[]")
            }
        }

        assertEquals(
            listOf(ExchangeRate(ExchangeCurrency.EUR, BigDecimal("560"), "2026-11-25")),
            result.rates
        )
    }

    @Test
    fun returnsAnEmptyListForSuccessfulEmptyResponses() = runBlocking {
        val result = refresh { decode("[]") }

        assertTrue(result.rates.isEmpty())
    }

    @Test
    fun ignoresImpossibleDatesWhenChoosingTheLatestQuote() = runBlocking {
        val result = refresh { base ->
            if (base == "USD") {
                decode(
                    """
                    [
                        {"base":"USD","quote":"KZT","rate":510,"date":"2026-02-30"},
                        {"base":"USD","quote":"KZT","rate":500,"date":"2026-02-27"}
                    ]
                    """.trimIndent()
                )
            } else {
                emptyList()
            }
        }

        assertEquals(
            listOf(ExchangeRate(ExchangeCurrency.USD, BigDecimal("500"), "2026-02-27")),
            result.rates
        )
    }

    @Test
    fun returnsUsdWhenTheEurRequestFails() = runBlocking {
        val usd = ExchangeRate(ExchangeCurrency.USD, BigDecimal("500"), "2026-11-25")
        val result = refresh { base ->
            if (base == "EUR") throw IOException("EUR request failed")
            decode("""[{"base":"USD","quote":"KZT","rate":500,"date":"2026-11-25"}]""")
        }

        assertEquals(listOf(usd), result.rates)
    }

    @Test
    fun ignoresMalformedAndZeroPricesAlongsideAValidQuote() = runBlocking {
        val result = refresh { base ->
            if (base == "USD") {
                decode(
                    """
                    [
                        null,
                        {"base":"USD","quote":"KZT","rate":{"invalid":true},"date":"2026-11-28"},
                        {"base":"USD","quote":"KZT","rate":"unknown","date":"2026-11-27"},
                        {"base":"USD","quote":"KZT","rate":0,"date":"2026-11-26"},
                        {"base":"USD","quote":"KZT","rate":500.50,"date":"2026-11-25"}
                    ]
                    """.trimIndent()
                )
            } else {
                emptyList()
            }
        }

        assertEquals(
            listOf(ExchangeRate(ExchangeCurrency.USD, BigDecimal("500.50"), "2026-11-25")),
            result.rates
        )
        assertEquals(setOf(ExchangeCurrency.USD), result.updatedCurrencies)
    }

    @Test
    fun reportsTotalNetworkFailureWithNoSavedRates() = runBlocking {
        val result = refresh { throw IOException("Offline") }

        assertTrue(result.requestFailed)
        assertTrue(result.rates.isEmpty())
    }

    private suspend fun refresh(
        fetchRates: suspend (String) -> List<FrankfurterRate?>
    ): ExchangeRateRefresh = withExchangeRateCache(directory.root) { cache ->
        ExchangeRatesRepository(cache, fetchRates).refreshRates(emptyList())
    }

    private fun decode(json: String): List<FrankfurterRate?> =
        Gson().fromJson(json, object : TypeToken<List<FrankfurterRate?>>() {})
}
