package com.example.studentbudget.ui.exchange

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.studentbudget.R
import com.example.studentbudget.data.exchange.ExchangeCurrency
import com.example.studentbudget.data.exchange.ExchangeRate

@Composable
internal fun CurrencyConverter(
    rates: List<ExchangeRate>,
    currency: ExchangeCurrency,
    onCurrencyChange: (ExchangeCurrency) -> Unit,
    direction: ConversionDirection,
    onDirectionChange: (ConversionDirection) -> Unit,
    amount: String,
    onAmountChange: (String) -> Unit
) {
    val selectedRate = rates.firstOrNull { it.currency == currency } ?: rates.first()
    val currencyCode = selectedRate.currency.name
    val toTenge = direction == ConversionDirection.TO_KZT
    val inputCurrency = if (toTenge) currencyCode else "KZT"
    val outputCurrency = if (toTenge) "₸" else currencyCode
    val converted = convertAmount(amount, selectedRate.kztPerUnit, direction)
    val feedback = when (converted) {
        ConversionResult.InvalidAmount -> stringResource(R.string.exchange_invalid_amount)
        ConversionResult.UnavailableRate -> stringResource(
            R.string.exchange_selected_rate_unavailable, currencyCode
        )
        else -> null
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.exchange_converter),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLarge
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            rates.forEach { rate ->
                FilterChip(
                    selected = rate.currency == selectedRate.currency,
                    onClick = { onCurrencyChange(rate.currency) },
                    label = { Text(rate.currency.name) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(
                selected = toTenge,
                onClick = { onDirectionChange(ConversionDirection.TO_KZT) },
                label = { Text(stringResource(R.string.exchange_direction, currencyCode, "KZT")) }
            )
            FilterChip(
                selected = !toTenge,
                onClick = { onDirectionChange(ConversionDirection.FROM_KZT) },
                label = { Text(stringResource(R.string.exchange_direction, "KZT", currencyCode)) }
            )
        }
        OutlinedTextField(
            value = amount,
            onValueChange = onAmountChange,
            label = { Text(stringResource(R.string.exchange_amount, inputCurrency)) },
            singleLine = true,
            isError = converted == ConversionResult.InvalidAmount,
            supportingText = if (feedback != null) {
                {
                    Text(
                        text = feedback,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth()
        )
        if (converted is ConversionResult.Value) {
            Text(
                text = stringResource(
                    R.string.exchange_result,
                    formatExchangeAmount(converted.amount, fractionDigits = 2, fixedDecimals = true),
                    outputCurrency
                ),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.headlineSmall
            )
        }
    }
}
