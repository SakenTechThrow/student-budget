package com.example.studentbudget.data.importcsv

import com.example.studentbudget.data.Expense
import com.example.studentbudget.data.ExpenseCategory
import com.example.studentbudget.data.export.EXPENSE_CSV_HEADER
import java.io.Reader
import java.time.LocalDate
import java.time.format.DateTimeParseException

internal enum class CsvFileError { MISSING_HEADER, MALFORMED, TOO_LARGE }

internal class CsvImportException(val error: CsvFileError, val line: Int = 1) : Exception()

internal enum class CsvRowError { COLUMN_COUNT, DATE, TITLE, CATEGORY, AMOUNT }

internal sealed interface CsvImportRow {
    val line: Int

    data class Valid(override val line: Int, val expense: Expense) : CsvImportRow
    data class Invalid(override val line: Int, val error: CsvRowError) : CsvImportRow
}

internal data class ExpenseImportPreview(
    val rows: List<CsvImportRow>,
    val duplicateLines: Set<Int>
) {
    val invalidCount = rows.count { it is CsvImportRow.Invalid }
    val readyCount = rows.size - invalidCount - duplicateLines.size
    val validExpenses = rows.filterIsInstance<CsvImportRow.Valid>().map { it.expense }
}

internal fun previewExpenseImport(rows: List<CsvImportRow>, existing: List<Expense>): ExpenseImportPreview {
    val seen = existing.mapTo(HashSet(), Expense::importIdentity)
    val duplicates = rows.filterIsInstance<CsvImportRow.Valid>()
        .filterNot { seen.add(it.expense.importIdentity()) }
        .mapTo(HashSet()) { it.line }
    return ExpenseImportPreview(rows, duplicates)
}

internal fun Expense.importIdentity() = copy(id = 0, title = title.trim())

internal fun readExpenseCsv(input: Reader): List<CsvImportRow> {
    val text = buildString {
        val buffer = CharArray(8192)
        while (true) {
            val count = input.read(buffer)
            if (count == -1) break
            if (length + count > MAX_CHARS) throw CsvImportException(CsvFileError.TOO_LARGE)
            append(buffer, 0, count)
        }
    }
    val csv = CsvRecords(text.removePrefix("\uFEFF"))
    val header = csv.next()?.fields?.map { it.trim() }
        ?: throw CsvImportException(CsvFileError.MISSING_HEADER)
    val names = EXPENSE_CSV_HEADER.split(',')
    if (header.size != header.toSet().size || !header.containsAll(names)) {
        throw CsvImportException(CsvFileError.MISSING_HEADER)
    }

    val (dateColumn, titleColumn, categoryColumn, amountColumn) = names.map(header::indexOf)
    return buildList {
        while (true) {
            val record = csv.next() ?: break
            if (record.fields.size == 1 && record.fields.single().isBlank()) continue
            if (size == MAX_ROWS) throw CsvImportException(CsvFileError.TOO_LARGE)
            val line = record.line
            val fields = record.fields
            if (fields.size != header.size) {
                add(CsvImportRow.Invalid(line, CsvRowError.COLUMN_COUNT))
                continue
            }
            val dateText = fields[dateColumn].trim()
            val date = if (ISO_DATE.matches(dateText)) parseDate(dateText) else null
            val title = fields[titleColumn].trim()
            val categoryText = fields[categoryColumn].trim()
            val category = ExpenseCategory.entries.firstOrNull { it.displayName == categoryText }
            val amount = fields[amountColumn].trim().toIntOrNull()
            val error = when {
                date == null -> CsvRowError.DATE
                title.isEmpty() -> CsvRowError.TITLE
                category == null -> CsvRowError.CATEGORY
                amount == null || amount <= 0 -> CsvRowError.AMOUNT
                else -> null
            }
            if (error == null) {
                val expense = Expense(
                    id = 0,
                    title = title,
                    amount = checkNotNull(amount),
                    category = checkNotNull(category),
                    purchaseDate = checkNotNull(date)
                )
                add(CsvImportRow.Valid(line, expense))
            } else {
                add(CsvImportRow.Invalid(line, error))
            }
        }
    }
}

private fun parseDate(value: String): LocalDate? = try {
    LocalDate.parse(value)
} catch (_: DateTimeParseException) {
    null
}

private data class CsvRecord(val line: Int, val fields: List<String>)

private class CsvRecords(private val text: String) {
    private var position = 0
    private var line = 1

    fun next(): CsvRecord? {
        if (position == text.length) return null
        val recordLine = line
        val fields = mutableListOf<String>()
        do {
            if (fields.size == MAX_COLUMNS) throw CsvImportException(CsvFileError.TOO_LARGE)
            fields += if (text.getOrNull(position) == '"') quotedField(recordLine) else plainField(recordLine)
            if (text.getOrNull(position) != ',') break
            position++
        } while (true)

        if (position < text.length) {
            if (!isLineBreak()) fail(recordLine)
            takeLineBreak()
        }
        return CsvRecord(recordLine, fields)
    }

    private fun plainField(recordLine: Int): String {
        val start = position
        while (position < text.length && text[position] != ',' && !isLineBreak()) {
            if (text[position] == '"') fail(recordLine)
            position++
        }
        return text.substring(start, position)
    }

    private fun quotedField(recordLine: Int): String = buildString {
        position++
        while (position < text.length) {
            when {
                text[position] == '"' -> {
                    position++
                    if (text.getOrNull(position) != '"') return@buildString
                    append('"')
                    position++
                }
                isLineBreak() -> append(takeLineBreak())
                else -> append(text[position++])
            }
        }
        fail(recordLine)
    }

    private fun isLineBreak(): Boolean = text[position] == '\r' || text[position] == '\n'

    private fun takeLineBreak(): String {
        val start = position
        if (text[position++] == '\r' && text.getOrNull(position) == '\n') position++
        line++
        return text.substring(start, position)
    }

    private fun fail(line: Int): Nothing = throw CsvImportException(CsvFileError.MALFORMED, line)
}

private const val MAX_COLUMNS = 64
internal const val MAX_ROWS = 10_000
private const val MAX_CHARS = 4_000_000
private val ISO_DATE = Regex("[0-9]{4}-[0-9]{2}-[0-9]{2}")
