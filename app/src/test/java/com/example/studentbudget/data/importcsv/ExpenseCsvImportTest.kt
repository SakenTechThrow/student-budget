package com.example.studentbudget.data.importcsv

import com.example.studentbudget.data.Expense
import com.example.studentbudget.data.ExpenseCategory
import com.example.studentbudget.data.ExpenseRepository
import com.example.studentbudget.data.FakeExpenseDao
import com.example.studentbudget.data.export.EXPENSE_CSV_HEADER
import com.example.studentbudget.data.export.writeExpenseCsv
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ExpenseCsvImportTest {
    @Test
    fun readsTheExportFormatWithBomUnicodeAndMultilineQuotedFields() {
        val expense = Expense(23, "Обед, \"комбо\"\r\nна двоих", 1500, ExpenseCategory.FOOD, LocalDate.of(2026, 1, 5))
        val exported = buildString {
            append('\uFEFF')
            writeExpenseCsv(listOf(expense), this)
        }

        assertEquals(listOf(CsvImportRow.Valid(2, expense.copy(id = 0))), readExpenseCsv(exported.reader()))
    }

    @Test
    fun validatesRowsWithoutDiscardingValidEntriesAndReportsPhysicalLineNumbers() {
        val text = EXPENSE_CSV_HEADER + "\n" +
            "2026-01-05,\"Lunch\nwith friends\",Food,1500\n" +
            "2026-02-30,Bus,Transport,120\n" +
            "2026-01-05, ,Food,120\n" +
            "2026-01-05,Course,Unknown,1000\n" +
            "2026-01-05,Phone,Shopping,2147483648\n" +
            "2026-01-05,Short,Food\n" +
            "2026-01-05,Bus,Transport,120"
        val rows = readExpenseCsv(text.reader())

        assertEquals(listOf(2, 9), rows.filterIsInstance<CsvImportRow.Valid>().map { it.line })
        assertEquals(
            listOf(
                CsvImportRow.Invalid(4, CsvRowError.DATE),
                CsvImportRow.Invalid(5, CsvRowError.TITLE),
                CsvImportRow.Invalid(6, CsvRowError.CATEGORY),
                CsvImportRow.Invalid(7, CsvRowError.AMOUNT),
                CsvImportRow.Invalid(8, CsvRowError.COLUMN_COUNT)
            ),
            rows.filterIsInstance<CsvImportRow.Invalid>()
        )
    }

    @Test
    fun rejectsMissingHeadersBrokenQuotesAndOversizedFiles() {
        val missingHeader = assertThrows(CsvImportException::class.java) {
            readExpenseCsv("title,amount\nLunch,1500".reader())
        }
        val malformed = assertThrows(CsvImportException::class.java) {
            readExpenseCsv((EXPENSE_CSV_HEADER + "\n2026-01-05,\"unfinished").reader())
        }
        val oversized = assertThrows(CsvImportException::class.java) {
            val text = EXPENSE_CSV_HEADER + "\n" + "2026-01-05,Lunch,Food,1500\n".repeat(MAX_ROWS + 1)
            readExpenseCsv(text.reader())
        }

        assertEquals(CsvFileError.MISSING_HEADER, missingHeader.error)
        assertEquals(CsvFileError.MALFORMED, malformed.error)
        assertEquals(2, malformed.line)
        assertEquals(CsvFileError.TOO_LARGE, oversized.error)
    }

    @Test
    fun classifiesDuplicatesInTheFileAndDatabaseAndChecksAgainOnImport() = runBlocking {
        val repository = ExpenseRepository(FakeExpenseDao())
        val rows = readExpenseCsv(
            (EXPENSE_CSV_HEADER + "\n2026-01-05,Lunch,Food,1500\n" +
                "2026-01-05, Lunch ,Food,1500\n2026-01-05,Bus,Transport,120").reader()
        )
        val first = previewExpenseImport(rows, emptyList())
        assertEquals(setOf(3), first.duplicateLines)
        assertEquals(2, first.readyCount)
        assertEquals(2, repository.importExpenses(first.validExpenses, includeDuplicates = false))

        assertEquals(0, repository.importExpenses(first.validExpenses, includeDuplicates = false))
        val repeated = previewExpenseImport(rows, repository.expenses.first())
        assertEquals(setOf(2, 3, 4), repeated.duplicateLines)
        assertEquals(0, repeated.readyCount)
        assertEquals(3, repository.importExpenses(repeated.validExpenses, includeDuplicates = true))
        assertEquals(5, repository.expenses.first().size)
    }
}
