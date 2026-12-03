package com.example.studentbudget.ui.profile

import com.example.studentbudget.data.ExpenseCategory
import com.example.studentbudget.ui.statistics.MonthlyStatistics

internal data class CategoryBudget(val category: ExpenseCategory, val budget: MonthlyBudget)

/** Reuse the purchase-month totals; category limits never consume the overall limit. */
internal fun MonthlyStatistics.categoryBudgets(limits: Map<ExpenseCategory, Long>): List<CategoryBudget> {
    val spending = categories.toMap()
    return ExpenseCategory.entries.mapNotNull { category ->
        limits[category]?.let { limit ->
            CategoryBudget(category, MonthlyBudget(spending[category] ?: 0L, limit))
        }
    }
}
