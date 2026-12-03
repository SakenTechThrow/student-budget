package com.example.studentbudget.ui.exchange

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import com.example.studentbudget.data.exchange.ExchangeRateNetwork
import com.example.studentbudget.data.exchange.ExchangeRatesRepository
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

internal class ExchangeRatesViewModel(
    private val repository: ExchangeRatesRepository
) : ViewModel() {
    private val mutableState = MutableStateFlow<ExchangeRatesState>(ExchangeRatesState.Loading)
    val state = mutableState.asStateFlow()
    private var request: Job? = null

    fun loadRates() {
        if (request?.isActive == true) return

        request = viewModelScope.launch {
            var savedRates = (mutableState.value as? ExchangeRatesState.Success)?.rates.orEmpty()
            mutableState.value = ExchangeRatesState.Loading
            try {
                if (savedRates.isEmpty()) savedRates = repository.cachedRates()
                val refresh = repository.refreshRates(savedRates)
                mutableState.value = when {
                    refresh.rates.isNotEmpty() -> ExchangeRatesState.Success(
                        rates = refresh.rates,
                        updatedCurrencies = refresh.updatedCurrencies,
                        cacheWriteFailed = refresh.cacheWriteFailed
                    )
                    refresh.requestFailed -> ExchangeRatesState.Error
                    else -> ExchangeRatesState.Empty
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                mutableState.value = if (savedRates.isEmpty()) {
                    ExchangeRatesState.Error
                } else {
                    ExchangeRatesState.Success(savedRates)
                }
            }
        }
    }

    companion object {
        fun factory(context: Context) = viewModelFactory {
            initializer { ExchangeRatesViewModel(ExchangeRateNetwork.repository(context)) }
        }
    }
}
