package com.example.studentbudget.ui.export

import android.content.ContentResolver
import android.database.sqlite.SQLiteException
import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.studentbudget.data.Expense
import com.example.studentbudget.data.ExpenseRepository
import com.example.studentbudget.data.export.ExpenseExportRequest
import com.example.studentbudget.data.export.ExportPeriod
import com.example.studentbudget.data.export.writeExpenseCsv
import java.io.IOException
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal sealed interface ExpenseExportState {
    data object Idle : ExpenseExportState
    data object Preparing : ExpenseExportState
    data class ChooseDestination(val request: ExpenseExportRequest) : ExpenseExportState
    data object WaitingForDestination : ExpenseExportState
    data object Saving : ExpenseExportState
    data object NothingToExport : ExpenseExportState
    data object Saved : ExpenseExportState
    data object ReadFailed : ExpenseExportState
    data object WriteFailed : ExpenseExportState
    data object PickerUnavailable : ExpenseExportState
}

internal class ExpenseExportViewModel(
    private val repository: ExpenseRepository,
    private val resolver: ContentResolver,
    private val savedState: SavedStateHandle
) : ViewModel() {
    private var snapshot: List<Expense>? = null
    private val mutableState = MutableStateFlow<ExpenseExportState>(
        if (pendingRequest() == null) ExpenseExportState.Idle
        else ExpenseExportState.WaitingForDestination
    )
    val state = mutableState.asStateFlow()

    fun prepare(period: ExportPeriod) {
        when (mutableState.value) {
            ExpenseExportState.Preparing,
            is ExpenseExportState.ChooseDestination,
            ExpenseExportState.WaitingForDestination,
            ExpenseExportState.Saving -> return
            else -> Unit
        }

        val request = ExpenseExportRequest(period, LocalDate.now())
        mutableState.value = ExpenseExportState.Preparing
        viewModelScope.launch {
            val expenses = loadExpenses(request) ?: return@launch
            if (expenses.isEmpty()) {
                finish(ExpenseExportState.NothingToExport)
            } else {
                snapshot = expenses
                mutableState.value = ExpenseExportState.ChooseDestination(request)
            }
        }
    }

    fun onPickerLaunched(request: ExpenseExportRequest) {
        savedState[PERIOD_KEY] = request.period.name
        savedState[DATE_KEY] = request.date.toString()
        mutableState.value = ExpenseExportState.WaitingForDestination
    }

    fun onPickerUnavailable() = finish(ExpenseExportState.PickerUnavailable)

    fun onDestinationSelected(uri: Uri?) {
        val request = pendingRequest() ?: return
        if (uri == null) {
            finish(ExpenseExportState.Idle)
            return
        }

        // Release the pending result so that it cannot start a second write.
        clearPendingRequest()
        mutableState.value = ExpenseExportState.Saving
        viewModelScope.launch {
            // Rebuild the snapshot if Android recreated the process with the picker open.
            val expenses = snapshot ?: loadExpenses(request) ?: return@launch
            val result = try {
                withContext(Dispatchers.IO) {
                    val stream = resolver.openOutputStream(uri, "wt")
                        ?: throw IOException("No stream for the selected document")
                    stream.bufferedWriter(Charsets.UTF_8).use { writeExpenseCsv(expenses, it) }
                }
                ExpenseExportState.Saved
            } catch (_: IOException) {
                ExpenseExportState.WriteFailed
            } catch (_: SecurityException) {
                ExpenseExportState.WriteFailed
            } catch (_: IllegalArgumentException) {
                ExpenseExportState.WriteFailed
            }
            finish(result)
        }
    }

    private suspend fun loadExpenses(request: ExpenseExportRequest): List<Expense>? = try {
        withContext(Dispatchers.IO) { request.select(repository.expenses.first()) }
    } catch (_: SQLiteException) {
        finish(ExpenseExportState.ReadFailed)
        null
    }

    private fun pendingRequest(): ExpenseExportRequest? {
        val period = savedState.get<String>(PERIOD_KEY) ?: return null
        val date = savedState.get<String>(DATE_KEY) ?: return null
        return ExpenseExportRequest(ExportPeriod.valueOf(period), LocalDate.parse(date))
    }

    private fun finish(result: ExpenseExportState) {
        clearPendingRequest()
        snapshot = null
        mutableState.value = result
    }

    private fun clearPendingRequest() {
        savedState.remove<String>(PERIOD_KEY)
        savedState.remove<String>(DATE_KEY)
    }

    private companion object {
        const val PERIOD_KEY = "expenseExportPeriod"
        const val DATE_KEY = "expenseExportDate"
    }
}
