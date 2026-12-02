package com.example.studentbudget.data.export

import com.example.studentbudget.data.Expense
import java.time.LocalDate
import java.time.YearMonth

internal const val EXPENSE_CSV_HEADER = "date,title,category,amount_kzt"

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

internal fun writeExpenseCsv(expenses: List<Expense>, output: Appendable) {
    output.append(EXPENSE_CSV_HEADER).append("\r\n")
    for (expense in expenses) {
        output.append(expense.purchaseDate.toString()).append(',')
        output.appendCsvText(expense.title)
        output.append(',')
        output.appendCsvText(expense.category.displayName)
        output.append(',').append(expense.amount.toString()).append("\r\n")
    }
}

private fun Appendable.appendCsvText(value: String) {
    append('"')
    // Keep spreadsheet applications from evaluating user-entered titles as formulas.
    val first = value.firstOrNull()
    val firstNonWhitespace = value.firstOrNull { !it.isWhitespace() }
    if (first == '\t' || first == '\r' || first == '\n' ||
        firstNonWhitespace in listOf('=', '+', '-', '@', '＝', '＋', '－', '＠')
    ) {
        append('\'')
    }
    append(value.replace("\"", "\"\""))
    append('"')
}
