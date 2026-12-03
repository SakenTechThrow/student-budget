package com.example.studentbudget.ui.exchange

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class TengeConversionTest {
    private val usd = BigDecimal("500")
    private val eur = BigDecimal("600")

    @Test
    fun convertsInBothDirectionsAtTheFixedUsdRate() {
        assertEquals(value("5000.00"), convertAmount("10", usd, ConversionDirection.TO_KZT))
        assertEquals(value("10.00"), convertAmount("5000", usd, ConversionDirection.FROM_KZT))
    }

    @Test
    fun convertsInBothDirectionsAtTheFixedEurRate() {
        assertEquals(value("6000.00"), convertAmount("10", eur, ConversionDirection.TO_KZT))
        assertEquals(value("10.00"), convertAmount("6000", eur, ConversionDirection.FROM_KZT))
    }

    @Test
    fun acceptsDotAndCommaDecimals() {
        assertEquals(value("625.00"), convertAmount(" 1.25 ", usd, ConversionDirection.TO_KZT))
        assertEquals(value("625.00"), convertAmount("1,25", usd, ConversionDirection.TO_KZT))
        assertEquals(value("250.00"), convertAmount(".5", usd, ConversionDirection.TO_KZT))
        assertEquals(value("250.00"), convertAmount(",5", usd, ConversionDirection.TO_KZT))
        assertEquals(value("500.00"), convertAmount("1.", usd, ConversionDirection.TO_KZT))
    }

    @Test
    fun roundsEachDirectionToTwoDecimalPlaces() {
        assertEquals(value("1.01"), convertAmount("1.005", BigDecimal.ONE, ConversionDirection.TO_KZT))
        assertEquals(value("0.17"), convertAmount("100", eur, ConversionDirection.FROM_KZT))
    }

    @Test
    fun distinguishesMissingAndInvalidInput() {
        assertEquals(ConversionResult.EnterAmount, convertAmount(" ", usd, ConversionDirection.TO_KZT))
        for (input in listOf("0", "0.00", "-4", "1.2.3", "2e9", "1,5.0", "abc")) {
            assertEquals(
                "Input: " + input,
                ConversionResult.InvalidAmount,
                convertAmount(input, usd, ConversionDirection.TO_KZT)
            )
        }
    }

    @Test
    fun doesNotDivideByAnUnavailableRate() {
        assertEquals(
            ConversionResult.UnavailableRate,
            convertAmount("10", null, ConversionDirection.FROM_KZT)
        )
        assertEquals(
            ConversionResult.UnavailableRate,
            convertAmount("10", BigDecimal.ZERO, ConversionDirection.FROM_KZT)
        )
    }

    private fun value(amount: String) = ConversionResult.Value(BigDecimal(amount))
}
