package com.example.studentbudget.data.settings

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.studentbudget.data.ExpenseCategory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SettingsRepositoryTest {
    @get:Rule val folder = TemporaryFolder()

    @Test
    fun savesSettingsAcrossClosingAndReopeningTheDataStore() = runBlocking {
        val file = File(folder.root, "budget.preferences_pb")
        suspend fun withRepository(block: suspend (SettingsRepository) -> Unit) {
            val job = SupervisorJob()
            val store = PreferenceDataStoreFactory.create(
                scope = CoroutineScope(Dispatchers.IO + job),
                produceFile = { file }
            )
            try {
                block(SettingsRepository(store))
            } finally {
                job.cancelAndJoin()
            }
        }

        withRepository { repository ->
            assertEquals(BudgetSettings(), repository.settings.first())
            repository.setProfileName("  Aidyn  ")
            repository.setTheme(BudgetTheme.DARK)
            repository.setExpenseSort(ExpenseSort.HIGHEST_AMOUNT_FIRST)
            repository.setMonthlyLimit(2_500)
            repository.setCategoryLimit(ExpenseCategory.FOOD, 1_000)
            repository.setCategoryLimit(ExpenseCategory.TRANSPORT, 1_500)
            repository.setCategoryLimit(ExpenseCategory.FOOD, 1_100)
        }
        withRepository { repository ->
            assertEquals(
                BudgetSettings(
                    "Aidyn", BudgetTheme.DARK, ExpenseSort.HIGHEST_AMOUNT_FIRST, 2_500,
                    mapOf(ExpenseCategory.FOOD to 1_100L, ExpenseCategory.TRANSPORT to 1_500L)
                ),
                repository.settings.first()
            )
            repository.setCategoryLimit(ExpenseCategory.FOOD, null)
            assertEquals(2_500L, repository.settings.first().monthlyLimit)
            repository.setMonthlyLimit(null)
        }
        withRepository { repository ->
            val saved = repository.settings.first()
            assertNull(saved.monthlyLimit)
            assertEquals(mapOf(ExpenseCategory.TRANSPORT to 1_500L), saved.categoryLimits)
            assertEquals(BudgetTheme.DARK, saved.theme)
            assertEquals("Aidyn", saved.profileName)
        }
    }

    @Test
    fun invalidLimitsDoNotChangeSavedValues() = runBlocking {
        val job = SupervisorJob()
        val repository = SettingsRepository(PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job),
            produceFile = { File(folder.root, "invalid.preferences_pb") }
        ))
        try {
            repository.setMonthlyLimit(2_500)
            repository.setCategoryLimit(ExpenseCategory.FOOD, 1_000)
            for (invalid in listOf(0L, -1L, Long.MIN_VALUE)) {
                try {
                    repository.setMonthlyLimit(invalid)
                    throw AssertionError("Invalid overall limit accepted: $invalid")
                } catch (_: IllegalArgumentException) { /* expected */ }
                try {
                    repository.setCategoryLimit(ExpenseCategory.FOOD, invalid)
                    throw AssertionError("Invalid category limit accepted: $invalid")
                } catch (_: IllegalArgumentException) { /* expected */ }
            }
            assertEquals(2_500L, repository.settings.first().monthlyLimit)
            assertEquals(mapOf(ExpenseCategory.FOOD to 1_000L), repository.settings.first().categoryLimits)
        } finally {
            job.cancelAndJoin()
        }
    }
}
