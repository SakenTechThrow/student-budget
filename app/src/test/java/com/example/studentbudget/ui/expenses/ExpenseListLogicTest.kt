package com.example.studentbudget.ui.expenses

import com.example.studentbudget.data.Expense
import com.example.studentbudget.data.ExpenseCategory
import com.example.studentbudget.data.settings.ExpenseSort
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseListLogicTest {
    private val sample = listOf(
        Expense(1, "Bus", 120, ExpenseCategory.TRANSPORT, LocalDate.of(2026, 11, 30)),
        Expense(2, "Lunch", 1500, ExpenseCategory.FOOD, LocalDate.of(2026, 12, 1)),
        Expense(3, "Coffee", 1500, ExpenseCategory.FOOD, LocalDate.of(2026, 12, 2)),
        Expense(4, "Book", 600, ExpenseCategory.EDUCATION, LocalDate.of(2026, 11, 15))
    )

    @Test fun categorySummaryUsesAllExpenses() {
        assertEquals(3000L, categoryTotals(sample)[ExpenseCategory.FOOD])
        assertEquals(120L, categoryTotals(sample)[ExpenseCategory.TRANSPORT])
    }

    @Test fun newestSortUsesPurchaseDateThenId() {
        assertEquals(listOf(3, 2, 1, 4),
            visibleExpenses(sample, null, ExpenseSort.NEWEST_FIRST).map { it.id })
    }

    @Test fun equalAmountShowsNewestFirst() {
        assertEquals(listOf(3, 2, 4, 1),
            visibleExpenses(sample, null, ExpenseSort.HIGHEST_AMOUNT_FIRST).map { it.id })
    }

    @Test fun searchIgnoresCaseAndOuterSpaces() {
        assertEquals(listOf(3, 2),
            visibleExpenses(sample, null, ExpenseSort.NEWEST_FIRST, "  fOoD  ").filter {
                it.category == ExpenseCategory.FOOD
            }.map { it.id })
        assertEquals(listOf(2), visibleExpenses(sample, null, ExpenseSort.NEWEST_FIRST, " lun ").map { it.id })
    }

    @Test fun searchMonthAndCategoryWorkTogether() {
        val result = visibleExpenses(
            sample, ExpenseCategory.FOOD, ExpenseSort.NEWEST_FIRST,
            query = "l", month = YearMonth.of(2026, 12)
        )
        assertEquals(listOf(2), result.map { it.id })
    }

    @Test fun emptyQueryAndNoFiltersReturnEveryExpense() {
        assertEquals(4, visibleExpenses(sample, null, ExpenseSort.NEWEST_FIRST, "   ").size)
        assertTrue(visibleExpenses(emptyList(), null, ExpenseSort.NEWEST_FIRST).isEmpty())
    }

    @Test fun copyCreatesNewDraftWithTodayDate() {
        val today = LocalDate.of(2026, 12, 2)
        val copied = copyExpenseDraft(sample[1], today)
        assertEquals(0, copied.id)
        assertEquals("Lunch", copied.title)
        assertEquals(1500, copied.amount)
        assertEquals(ExpenseCategory.FOOD, copied.category)
        assertEquals(today, copied.purchaseDate)
    }
}
