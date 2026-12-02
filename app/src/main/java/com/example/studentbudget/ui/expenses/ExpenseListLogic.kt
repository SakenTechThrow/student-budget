package com.example.studentbudget.ui.expenses

import com.example.studentbudget.data.Expense
import com.example.studentbudget.data.ExpenseCategory
import com.example.studentbudget.data.settings.ExpenseSort
import java.time.YearMonth

/** Derive category totals from all saved expenses, not from the visible search result. */
internal fun categoryTotals(expenses: List<Expense>): Map<ExpenseCategory, Long> =
    expenses.groupBy { it.category }.mapValues { (_, entries) ->
        entries.sumOf { it.amount.toLong() }
    }

/** Apply search and all selected filters before sorting the visible journal. */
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

/** A copied expense is a new purchase: preserve its details but use today's date and a new ID. */
internal fun copyExpenseDraft(expense: Expense, today: java.time.LocalDate = java.time.LocalDate.now()): Expense =
    expense.copy(id = 0, purchaseDate = today)
