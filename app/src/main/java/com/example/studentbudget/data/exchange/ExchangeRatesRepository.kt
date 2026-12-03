package com.example.studentbudget.data.exchange

import com.google.gson.JsonParseException
import java.io.IOException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import retrofit2.HttpException

internal class ExchangeRatesRepository(
    private val fetchRates: suspend (String) -> List<FrankfurterRate>
) {
    suspend fun loadRates(): List<ExchangeRate> {
        val results = fetchQuotes()
        if (results.all { it.isFailure }) results.first().getOrThrow()
        return results.mapNotNull { it.getOrNull() }
    }

    suspend fun refreshRates(
        cache: ExchangeRateCache,
        savedRates: List<ExchangeRate>
    ): ExchangeRateRefresh {
        val results = fetchQuotes()
        val received = results.mapNotNull { it.getOrNull() }
        var cacheWriteFailed = false
        val rates = if (received.isEmpty()) {
            savedRates
        } else {
            val latest = latestExchangeRates(savedRates, received)
            try {
                cache.save(latest)
            } catch (_: IOException) {
                cacheWriteFailed = true
                latest
            }
        }
        return ExchangeRateRefresh(
            rates = rates,
            updatedCurrencies = rates.filter { it in received }.mapTo(mutableSetOf()) { it.currency },
            requestFailed = results.any { it.isFailure },
            cacheWriteFailed = cacheWriteFailed
        )
    }

    private suspend fun fetchQuotes(): List<Result<ExchangeRate?>> = coroutineScope {
        ExchangeCurrency.entries.map { currency ->
            async { fetchQuote(currency) }
        }.awaitAll()
    }

    private suspend fun fetchQuote(currency: ExchangeCurrency): Result<ExchangeRate?> = try {
        val latest = fetchRates(currency.name)
            .mapNotNull { it.toExchangeRate(currency) }
            .maxByOrNull { it.date }
        Result.success(latest)
    } catch (error: IOException) {
        Result.failure(error)
    } catch (error: HttpException) {
        Result.failure(error)
    } catch (error: JsonParseException) {
        Result.failure(error)
    }

    private fun FrankfurterRate.toExchangeRate(currency: ExchangeCurrency): ExchangeRate? {
        if (base != currency.name || quote != "KZT") return null
        return ExchangeRate.validated(currency, rate, date)
    }
}

internal data class ExchangeRateRefresh(
    val rates: List<ExchangeRate>,
    val updatedCurrencies: Set<ExchangeCurrency>,
    val requestFailed: Boolean,
    val cacheWriteFailed: Boolean
)
