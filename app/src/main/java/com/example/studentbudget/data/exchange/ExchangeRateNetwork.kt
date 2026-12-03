package com.example.studentbudget.data.exchange

import android.content.Context
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

private val Context.exchangeRatePreferences by preferencesDataStore(
    name = "exchange_rates",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

internal object ExchangeRateNetwork {
    private val api: FrankfurterApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.frankfurter.dev/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FrankfurterApi::class.java)
    }

    fun repository(context: Context): ExchangeRatesRepository = ExchangeRatesRepository(
        cache = ExchangeRateCache(context.applicationContext.exchangeRatePreferences),
        fetchRates = api::getRates
    )
}
