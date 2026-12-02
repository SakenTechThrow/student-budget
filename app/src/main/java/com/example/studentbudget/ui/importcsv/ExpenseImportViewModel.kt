package com.example.studentbudget.ui.importcsv

import android.content.ContentResolver
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.studentbudget.data.ExpenseRepository
import com.example.studentbudget.data.importcsv.CsvFileError
import com.example.studentbudget.data.importcsv.CsvImportException
import com.example.studentbudget.data.importcsv.ExpenseImportPreview
import com.example.studentbudget.data.importcsv.previewExpenseImport
import com.example.studentbudget.data.importcsv.readExpenseCsv
import java.io.IOException
import java.io.InputStreamReader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal sealed interface ExpenseImportState {
    data object Idle : ExpenseImportState
    data object Picking : ExpenseImportState
    data object Reading : ExpenseImportState
    data class Preview(val data: ExpenseImportPreview, val writeFailed: Boolean = false) : ExpenseImportState
    data object Saving : ExpenseImportState
    data class Saved(val count: Int) : ExpenseImportState
    data class InvalidFile(val error: CsvFileError, val line: Int) : ExpenseImportState
    data object ReadFailed : ExpenseImportState
    data object PickerUnavailable : ExpenseImportState
}

internal class ExpenseImportViewModel(
    private val repository: ExpenseRepository,
    private val resolver: ContentResolver
) : ViewModel() {
    private val mutableState = MutableStateFlow<ExpenseImportState>(ExpenseImportState.Idle)
    val state = mutableState.asStateFlow()

    fun onPickerOpened() {
        mutableState.value = ExpenseImportState.Picking
    }

    fun onPickerUnavailable() {
        mutableState.value = ExpenseImportState.PickerUnavailable
    }

    fun onFileSelected(uri: Uri?) {
        if (uri == null) {
            mutableState.value = ExpenseImportState.Idle
            return
        }

        mutableState.value = ExpenseImportState.Reading
        viewModelScope.launch {
            mutableState.value = try {
                val preview = withContext(Dispatchers.IO) {
                    val stream = resolver.openInputStream(uri)
                        ?: throw IOException("No stream for the selected document")
                    val rows = InputStreamReader(stream, Charsets.UTF_8.newDecoder()).buffered().use(::readExpenseCsv)
                    previewExpenseImport(rows, repository.expenses.first())
                }
                ExpenseImportState.Preview(preview)
            } catch (error: CsvImportException) {
                ExpenseImportState.InvalidFile(error.error, error.line)
            } catch (_: IOException) {
                ExpenseImportState.ReadFailed
            } catch (_: SecurityException) {
                ExpenseImportState.ReadFailed
            } catch (_: IllegalArgumentException) {
                ExpenseImportState.ReadFailed
            } catch (_: SQLiteException) {
                ExpenseImportState.ReadFailed
            }
        }
    }

    fun dismissPreview() {
        if (mutableState.value is ExpenseImportState.Preview) {
            mutableState.value = ExpenseImportState.Idle
        }
    }

    fun confirm(includeDuplicates: Boolean) {
        val preview = (mutableState.value as? ExpenseImportState.Preview)?.data ?: return
        val count = if (includeDuplicates) preview.validExpenses.size else preview.readyCount
        if (count == 0) return
        mutableState.value = ExpenseImportState.Saving
        viewModelScope.launch {
            mutableState.value = try {
                ExpenseImportState.Saved(repository.importExpenses(preview.validExpenses, includeDuplicates))
            } catch (_: SQLiteException) {
                ExpenseImportState.Preview(preview, writeFailed = true)
            }
        }
    }
}
