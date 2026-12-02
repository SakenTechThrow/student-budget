package com.example.studentbudget.data.export

import com.example.studentbudget.data.Expense
import java.time.LocalDate
import java.time.YearMonth

internal enum class ExportPeriod {
    ALL, THIS_MONTH, LAST_MONTH
}

internal data class ExpenseExportRequest(val period: ExportPeriod, val date: LocalDate) {
    val fileName: String get() = "student-budget-$date.csv"

    fun select(expenses: List<Expense>): List<Expense> {
        val month = when (period) {
            ExportPeriod.ALL -> null
            ExportPeriod.THIS_MONTH -> YearMonth.from(date)
            ExportPeriod.LAST_MONTH -> YearMonth.from(date).minusMonths(1)
        }
        return expenses.asSequence()
            .filter { month == null || YearMonth.from(it.purchaseDate) == month }
            .sortedWith(compareByDescending<Expense> { it.purchaseDate }.thenByDescending { it.id })
            .toList()
    }
}
