package com.example.studentbudget.data.exchange

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first

internal class ExchangeRateCache(private val store: DataStore<Preferences>) {
    suspend fun read(): List<ExchangeRate> = store.data.first().readRates()

    suspend fun save(rates: List<ExchangeRate>): List<ExchangeRate> {
        if (rates.isEmpty()) return read()
        val preferences = store.edit { current ->
            latestExchangeRates(current.readRates(), rates).forEach { rate ->
                current[priceKey(rate.currency)] = rate.kztPerUnit.toString()
                current[dateKey(rate.currency)] = rate.date
            }
        }
        return preferences.readRates()
    }

    private fun Preferences.readRates(): List<ExchangeRate> =
        ExchangeCurrency.entries.mapNotNull { readRate(it) }

    private fun Preferences.readRate(currency: ExchangeCurrency): ExchangeRate? =
        ExchangeRate.validated(
            currency,
            this[priceKey(currency)]?.toBigDecimalOrNull(),
            this[dateKey(currency)]
        )

    private fun priceKey(currency: ExchangeCurrency) = stringPreferencesKey("${currency.name}_price")

    private fun dateKey(currency: ExchangeCurrency) = stringPreferencesKey("${currency.name}_date")
}
