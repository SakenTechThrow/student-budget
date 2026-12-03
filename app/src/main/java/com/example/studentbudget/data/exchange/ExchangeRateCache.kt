package com.example.studentbudget.data.exchange

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.first

internal class ExchangeRateCache(private val store: DataStore<Preferences>) {
    suspend fun read(): List<ExchangeRate> {
        val preferences = store.data.first()
        return ExchangeCurrency.entries.mapNotNull { currency ->
            preferences.readRate(currency)
        }
    }

    suspend fun save(rates: List<ExchangeRate>) {
        if (rates.isEmpty()) return
        store.edit { preferences ->
            rates.forEach { rate ->
                preferences[priceKey(rate.currency)] = rate.kztPerUnit.toPlainString()
                preferences[dateKey(rate.currency)] = rate.date
            }
        }
    }

    private fun Preferences.readRate(currency: ExchangeCurrency): ExchangeRate? =
        ExchangeRate.validated(
            currency,
            this[priceKey(currency)]?.toBigDecimalOrNull(),
            this[dateKey(currency)]
        )

    private fun priceKey(currency: ExchangeCurrency) = stringPreferencesKey("${currency.name}_price")

    private fun dateKey(currency: ExchangeCurrency) = stringPreferencesKey("${currency.name}_date")
}
