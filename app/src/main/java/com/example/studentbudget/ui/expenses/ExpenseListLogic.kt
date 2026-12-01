package com.example.studentbudget.ui.expenses

import com.example.studentbudget.data.Expense
import com.example.studentbudget.data.ExpenseCategory
import com.example.studentbudget.data.settings.ExpenseSort
import java.time.LocalDate
import java.time.YearMonth

/** Derive category totals and the visible journal rows from the same Room data. */
internal fun categoryTotals(expenses: List<Expense>): Map<ExpenseCategory, Long> =
    expenses.groupBy { it.category }.mapValues { (_, entries) ->
        entries.sumOf { it.amount.toLong() }
    }

internal fun hasActiveJournalFilters(
    query: String,
    category: ExpenseCategory?,
    month: YearMonth?,
    sort: ExpenseSort
): Boolean = query.isNotBlank() || category != null || month != null ||
    sort != ExpenseSort.NEWEST_FIRST

internal fun visibleExpenseTotal(expenses: List<Expense>): Long =
    expenses.sumOf { it.amount.toLong() }

internal fun visibleExpenses(
    expenses: List<Expense>,
    category: ExpenseCategory?,
    sort: ExpenseSort,
    query: String = "",
    month: YearMonth? = null
): List<Expense> {
    val cleanQuery = query.trim()
    val filtered = expenses.filter { expense ->
        (category == null || expense.category == category) &&
            (month == null || YearMonth.from(expense.purchaseDate) == month) &&
            (cleanQuery.isEmpty() || expense.title.contains(cleanQuery, ignoreCase = true))
    }

    return when (sort) {
        ExpenseSort.NEWEST_FIRST -> filtered.sortedWith(
            compareByDescending<Expense> { it.purchaseDate }.thenByDescending { it.id }
        )
        ExpenseSort.HIGHEST_AMOUNT_FIRST -> filtered.sortedWith(
            compareByDescending<Expense> { it.amount }.thenByDescending { it.id }
        )
    }
}

/** Prepare a new row from an existing expense without reusing its database ID. */
internal fun copyExpenseDraft(expense: Expense, today: LocalDate = LocalDate.now()): Expense =
    expense.copy(id = 0, purchaseDate = today)
