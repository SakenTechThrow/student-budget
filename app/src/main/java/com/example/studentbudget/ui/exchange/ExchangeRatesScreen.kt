package com.example.studentbudget.ui.exchange

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.studentbudget.R
import com.example.studentbudget.data.exchange.ExchangeCurrency
import com.example.studentbudget.data.exchange.ExchangeRate

@Composable
internal fun ExchangeRatesRoute(viewModel: ExchangeRatesViewModel) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var currency by rememberSaveable { mutableStateOf(ExchangeCurrency.USD) }
    var direction by rememberSaveable { mutableStateOf(ConversionDirection.TO_KZT) }
    var amount by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(viewModel) {
        viewModel.loadRates()
    }

    ExchangeRatesScreen(
        state = state,
        onRefresh = viewModel::loadRates,
        currency = currency,
        onCurrencyChange = { currency = it },
        direction = direction,
        onDirectionChange = { direction = it },
        amount = amount,
        onAmountChange = { amount = it }
    )
}

@Composable
private fun ExchangeRatesScreen(
    state: ExchangeRatesState,
    onRefresh: () -> Unit,
    currency: ExchangeCurrency,
    onCurrencyChange: (ExchangeCurrency) -> Unit,
    direction: ConversionDirection,
    onDirectionChange: (ConversionDirection) -> Unit,
    amount: String,
    onAmountChange: (String) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = stringResource(R.string.exchange_rates),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineMedium
        )
        when (state) {
            ExchangeRatesState.Loading -> RateProgress(R.string.exchange_loading)
            ExchangeRatesState.Empty, ExchangeRatesState.Error -> {
                val message = if (state == ExchangeRatesState.Error) {
                    R.string.exchange_error
                } else {
                    R.string.exchange_empty
                }
                Text(stringResource(message))
                Button(onClick = onRefresh) {
                    Text(stringResource(R.string.exchange_retry))
                }
            }
            is ExchangeRatesState.Success -> {
                ExchangeCurrency.entries.forEach { currency ->
                    RateCard(
                        currency = currency,
                        rate = state.rates.firstOrNull { it.currency == currency },
                        updated = currency in state.updatedCurrencies
                    )
                }
                if (state.cacheWriteFailed) {
                    Text(
                        text = stringResource(R.string.exchange_cache_write_error),
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (state.isRefreshing) RateProgress(R.string.exchange_refreshing)
                Button(onClick = onRefresh, enabled = !state.isRefreshing) {
                    Text(stringResource(R.string.exchange_refresh))
                }
            }
        }
        if (state != ExchangeRatesState.Loading) {
            CurrencyConverter(
                rates = (state as? ExchangeRatesState.Success)?.rates.orEmpty(),
                currency = currency,
                onCurrencyChange = onCurrencyChange,
                direction = direction,
                onDirectionChange = onDirectionChange,
                amount = amount,
                onAmountChange = onAmountChange
            )
        }
    }
}

@Composable
private fun RateProgress(message: Int) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
        Text(stringResource(message))
    }
}

@Composable
private fun RateCard(currency: ExchangeCurrency, rate: ExchangeRate?, updated: Boolean) {
    val status = when {
        rate == null -> R.string.exchange_quote_unavailable
        updated -> R.string.exchange_quote_updated
        else -> R.string.exchange_quote_saved
    }
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = if (rate == null) {
                    currency.name
                } else {
                    stringResource(
                        R.string.exchange_rate_value,
                        currency.name,
                        formatExchangeAmount(rate.kztPerUnit, fractionDigits = 4)
                    )
                },
                style = MaterialTheme.typography.titleMedium
            )
            if (rate != null) {
                Text(
                    text = stringResource(R.string.exchange_rate_date, rate.date),
                    style = MaterialTheme.typography.bodyMedium
                )
            }
            Text(
                text = stringResource(status),
                color = if (updated) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.tertiary
                },
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}
