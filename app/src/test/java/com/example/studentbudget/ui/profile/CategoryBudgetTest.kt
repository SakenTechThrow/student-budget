package com.example.studentbudget.ui.profile

import com.example.studentbudget.data.Expense
import com.example.studentbudget.data.ExpenseCategory
import com.example.studentbudget.ui.expenses.visibleExpenseTotal
import com.example.studentbudget.ui.expenses.visibleExpenses
import com.example.studentbudget.data.settings.ExpenseSort
import com.example.studentbudget.ui.statistics.statisticsFor
import com.example.studentbudget.viewmodel.MonthSummaries
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryBudgetTest {
    private val month = YearMonth.of(2027, 1)
    private val food = ExpenseCategory.FOOD
    private val expenses = listOf(
        Expense(1, "Lunch", 800, food, month.atDay(1)),
        Expense(2, "Bus", 1_200, ExpenseCategory.TRANSPORT, month.atDay(2)),
        Expense(3, "Dinner", 900, food, month.minusMonths(1).atEndOfMonth())
    )

    @Test
    fun specificationExampleMatchesJournalAndIndependentBudgets() {
        val current = expenses.statisticsFor(month)
        val previous = expenses.statisticsFor(month.minusMonths(1))
        assertEquals(1_100L, MonthSummaries(month, current, previous).difference)
        assertEquals(500L, MonthlyBudget(current.total, 2_500).balance)
        val category = current.categoryBudgets(mapOf(food to 1_000L)).single()
        assertEquals(200L, category.budget.balance)
        assertEquals(BudgetStatus.NEAR_LIMIT, category.budget.status)
        assertEquals(0.8f, category.budget.progress, 0f)
        for (period in listOf(month, month.minusMonths(1))) {
            val statistics = expenses.statisticsFor(period)
            statistics.categories.forEach { (categoryName, total) ->
                val rows = visibleExpenses(expenses, categoryName, ExpenseSort.NEWEST_FIRST, month = period)
                assertEquals(total, visibleExpenseTotal(rows))
                assertTrue(rows.all { it.category == categoryName && YearMonth.from(it.purchaseDate) == period })
            }
        }
    }

    @Test
    fun categoryLimitAppliesToEmptyAndNewMonthsWithoutIncludingOtherCategories() {
        val limits = mapOf(food to 1_000L, ExpenseCategory.EDUCATION to 2_000L)
        val current = expenses.statisticsFor(month).categoryBudgets(limits)
        assertEquals(listOf(800L, 0L), current.map { it.budget.spent })
        assertEquals(listOf(200L, 2_000L), current.map { it.budget.balance })
        val next = expenses.statisticsFor(month.plusMonths(1)).categoryBudgets(limits)
        assertEquals(listOf(1_000L, 2_000L), next.map { it.budget.balance })
        assertTrue(next.all { it.budget.status == BudgetStatus.WITHIN_LIMIT })
        assertTrue(expenses.statisticsFor(month).categoryBudgets(emptyMap()).isEmpty())
    }

    @Test
    fun comparisonHandlesLessUnchangedAndEmptyMonths() {
        val current = expenses.statisticsFor(month)
        val previous = expenses.statisticsFor(month.minusMonths(1))
        assertEquals(-1_100L, MonthSummaries(month, previous, current).difference)
        assertEquals(0L, MonthSummaries(month, current, current).difference)
        val empty = emptyList<Expense>().statisticsFor(month)
        assertEquals(0L, empty.total)
        assertEquals(0L, MonthSummaries(month, empty, empty).difference)
    }
}
