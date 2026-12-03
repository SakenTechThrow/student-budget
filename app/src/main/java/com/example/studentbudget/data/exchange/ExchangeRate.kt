package com.example.studentbudget.data.exchange

import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeParseException

enum class ExchangeCurrency {
    USD,
    EUR
}

data class ExchangeRate(
    val currency: ExchangeCurrency,
    val kztPerUnit: BigDecimal,
    val date: String
) {
    companion object {
        internal fun validated(
            currency: ExchangeCurrency,
            kztPerUnit: BigDecimal?,
            date: String?
        ): ExchangeRate? {
            if (kztPerUnit == null || kztPerUnit.signum() <= 0 || date?.length != 10) {
                return null
            }
            val parsedDate = try {
                LocalDate.parse(date)
            } catch (_: DateTimeParseException) {
                return null
            }
            if (parsedDate.year < 1) return null
            return ExchangeRate(currency, kztPerUnit, date)
        }
    }
}

internal fun latestExchangeRates(
    saved: List<ExchangeRate>,
    received: List<ExchangeRate>
): List<ExchangeRate> {
    val byCurrency = (received + saved).groupBy(ExchangeRate::currency)
    return ExchangeCurrency.entries.mapNotNull { currency ->
        byCurrency[currency]?.maxByOrNull(ExchangeRate::date)
    }
}
