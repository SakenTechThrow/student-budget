package com.example.studentbudget.data.exchange

import com.google.gson.JsonParseException
import java.io.IOException
import java.time.LocalDate
import java.time.format.DateTimeParseException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import retrofit2.HttpException

internal class ExchangeRatesRepository(
    private val fetchRates: suspend (String) -> List<FrankfurterRate>
) {
    suspend fun loadRates(): List<ExchangeRate> = coroutineScope {
        val results = ExchangeCurrency.entries.map { currency ->
            async { fetchQuote(currency) }
        }.awaitAll()
        if (results.all { it.isFailure }) results.first().getOrThrow()
        results.mapNotNull { it.getOrNull() }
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
        val price = rate ?: return null
        val rateDate = date ?: return null
        val quoteDate = try {
            LocalDate.parse(rateDate)
        } catch (_: DateTimeParseException) {
            return null
        }

        if (base != currency.name || quote != "KZT" || price.signum() <= 0) return null

        return ExchangeRate(currency, price, quoteDate.toString())
    }
}
