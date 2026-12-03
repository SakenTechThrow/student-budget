package com.example.studentbudget.data.export

import com.example.studentbudget.data.Expense
import com.example.studentbudget.data.ExpenseCategory
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpenseCsvTest {
    @Test
    fun selectsCalendarMonthsAcrossYearBoundaryAndSortsNewestFirst() {
        val january = LocalDate.of(2026, 1, 5)
        val december = LocalDate.of(2025, 12, 31)
        val november = LocalDate.of(2025, 11, 30)
        val data = listOf(
            expense(1, december),
            expense(2, january),
            expense(3, november),
            expense(4, january)
        )

        fun ids(period: ExportPeriod) = ExpenseExportRequest(period, january).select(data).map { it.id }

        assertEquals(listOf(4, 2, 1, 3), ids(ExportPeriod.ALL))
        assertEquals(listOf(4, 2), ids(ExportPeriod.THIS_MONTH))
        assertEquals(listOf(1), ids(ExportPeriod.LAST_MONTH))
        assertEquals("student-budget-2026-01-05.csv", ExpenseExportRequest(ExportPeriod.ALL, january).fileName)
        assertTrue(ExpenseExportRequest(ExportPeriod.LAST_MONTH, december).select(emptyList()).isEmpty())
    }

    @Test
    fun writesWholeTengeAndEscapesQuotesCommasAndLineBreaksInUnicodeTitles() {
        val date = LocalDate.of(2026, 1, 5)
        val csv = buildString {
            writeExpenseCsv(listOf(expense(1, date, "Обед, \"комбо\"\nна двоих")), this)
        }

        assertEquals(
            "date,title,category,amount_kzt\r\n" +
                "2026-01-05,\"Обед, \"\"комбо\"\"\nна двоих\",\"Food\",1500\r\n",
            csv
        )
    }

    @Test
    fun exportsFormulaLikeTitlesAsSpreadsheetText() {
        val date = LocalDate.of(2026, 1, 5)
        val csv = buildString {
            writeExpenseCsv(listOf(expense(1, date, "  =1+2"), expense(2, date, "-45")), this)
        }

        assertEquals(
            "date,title,category,amount_kzt\r\n" +
                "2026-01-05,\"'  =1+2\",\"Food\",1500\r\n" +
                "2026-01-05,\"'-45\",\"Food\",1500\r\n",
            csv
        )
    }

    private fun expense(id: Int, date: LocalDate, title: String = "Lunch") =
        Expense(id, title, 1500, ExpenseCategory.FOOD, date)
}
