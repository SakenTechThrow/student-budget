package com.example.studentbudget.ui.exchange

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat

private val decimalAmount = Regex("[0-9]+([.,][0-9]*)?|[.,][0-9]+")
private const val RESULT_DECIMAL_PLACES = 2

internal enum class ConversionDirection {
    TO_KZT,
    FROM_KZT
}

internal sealed interface ConversionResult {
    data object EnterAmount : ConversionResult
    data object InvalidAmount : ConversionResult
    data object UnavailableRate : ConversionResult
    data class Value(val amount: BigDecimal) : ConversionResult
}

internal fun convertAmount(
    input: String,
    kztPerUnit: BigDecimal?,
    direction: ConversionDirection
): ConversionResult {
    if (kztPerUnit == null || kztPerUnit.signum() <= 0) return ConversionResult.UnavailableRate

    val text = input.trim()
    if (text.isEmpty()) return ConversionResult.EnterAmount
    if (!decimalAmount.matches(text)) return ConversionResult.InvalidAmount
    val amount = text.replace(',', '.').toBigDecimalOrNull()
    if (amount == null || amount.signum() <= 0) return ConversionResult.InvalidAmount

    val converted = when (direction) {
        ConversionDirection.TO_KZT -> amount.multiply(kztPerUnit)
            .setScale(RESULT_DECIMAL_PLACES, RoundingMode.HALF_UP)
        ConversionDirection.FROM_KZT -> amount.divide(
            kztPerUnit, RESULT_DECIMAL_PLACES, RoundingMode.HALF_UP
        )
    }
    return ConversionResult.Value(converted)
}

internal fun formatExchangeAmount(
    amount: BigDecimal,
    fractionDigits: Int,
    fixedDecimals: Boolean = false
): String =
    NumberFormat.getNumberInstance().apply {
        maximumFractionDigits = fractionDigits
        if (fixedDecimals) minimumFractionDigits = fractionDigits
    }.format(amount)
