package com.example.studentbudget.ui.statistics

import com.example.studentbudget.data.Expense
import com.example.studentbudget.data.ExpenseCategory
import com.example.studentbudget.data.ExpenseRepository
import com.example.studentbudget.data.FakeExpenseDao
import com.example.studentbudget.data.export.EXPENSE_CSV_HEADER
import com.example.studentbudget.data.importcsv.previewExpenseImport
import com.example.studentbudget.data.importcsv.readExpenseCsv
import com.example.studentbudget.ui.profile.BudgetStatus
import com.example.studentbudget.ui.profile.MonthlyBudget
import com.example.studentbudget.ui.profile.categoryBudgets
import java.time.YearMonth
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class MonthlySpendingFlowTest {
    @Test
    fun updatesBothMonthsAndTheCurrentBudgetFromRepositoryChanges() = runBlocking {
        val repository = ExpenseRepository(FakeExpenseDao())
        val month = YearMonth.of(2026, 1)
        val previous = month.minusMonths(1)
        val emissions = Channel<List<Expense>>()
        val collector = launch { repository.expenses.collect { emissions.send(it) } }

        suspend fun assertTotals(current: Long, past: Long, balance: Long, status: BudgetStatus) {
            val expenses = withTimeout(5_000) { emissions.receive() }
            val monthlyTotal = expenses.statisticsFor(month).total
            val budget = MonthlyBudget(monthlyTotal, 2_000)
            assertEquals(current, monthlyTotal)
            assertEquals(past, expenses.statisticsFor(previous).total)
            assertEquals(balance, budget.balance)
            assertEquals(status, budget.status)
        }

        try {
            assertTotals(0, 0, 2_000, BudgetStatus.WITHIN_LIMIT)
            val lunch = repository.addExpense("Lunch", 1_620, ExpenseCategory.FOOD, month.atDay(1))
            assertTotals(1_620, 0, 380, BudgetStatus.NEAR_LIMIT)
            val edited = lunch.copy(amount = 2_100)
            repository.updateExpense(edited)
            assertTotals(2_100, 0, -100, BudgetStatus.EXCEEDED)
            repository.updateExpense(edited.copy(purchaseDate = previous.atEndOfMonth()))
            assertTotals(0, 2_100, 2_000, BudgetStatus.WITHIN_LIMIT)
            repository.deleteExpense(edited.id)
            assertTotals(0, 0, 2_000, BudgetStatus.WITHIN_LIMIT)
        } finally {
            collector.cancel()
        }
    }

    @Test
    fun importedPurchasesUpdateTheMonthTotalsAndIndependentBudgets() = runBlocking {
        val repository = ExpenseRepository(FakeExpenseDao())
        val month = YearMonth.of(2026, 1)
        val previous = month.minusMonths(1)
        val csv = """
            $EXPENSE_CSV_HEADER
            2026-01-01,Lunch,Food,800
            2026-01-02,Bus,Transport,1200
            2025-12-31,Dinner,Food,900
        """.trimIndent()
        val rows = readExpenseCsv(csv.reader())
        val preview = previewExpenseImport(rows, repository.expenses.first())
        assertEquals(3, repository.importExpenses(preview.validExpenses, includeDuplicates = false))

        val expenses = repository.expenses.first()
        val currentStats = expenses.statisticsFor(month)
        assertEquals(2_000L, currentStats.total)
        assertEquals(900L, expenses.statisticsFor(previous).total)
        assertEquals(500L, MonthlyBudget(currentStats.total, 2_500).balance)
        val food = currentStats.categoryBudgets(mapOf(ExpenseCategory.FOOD to 1_000L)).single().budget
        assertEquals(200L, food.balance)
        assertEquals(BudgetStatus.NEAR_LIMIT, food.status)

        assertEquals(0, repository.importExpenses(preview.validExpenses, includeDuplicates = false))
        assertEquals(expenses, repository.expenses.first())
    }
}
