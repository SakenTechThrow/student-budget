package com.example.studentbudget.ui.importcsv

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.studentbudget.R
import com.example.studentbudget.data.importcsv.CsvFileError
import com.example.studentbudget.data.importcsv.CsvImportRow
import com.example.studentbudget.data.importcsv.CsvRowError

@Composable
internal fun rememberExpenseImportAction(viewModel: ExpenseImportViewModel): @Composable () -> Unit {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
        viewModel::onFileSelected
    )
    val preview = state as? ExpenseImportState.Preview
    if (preview != null) {
        ImportPreviewDialog(preview, viewModel::dismissPreview, viewModel::confirm)
    }

    return remember(state, launcher, viewModel) {
        @Composable {
            ImportButton(state) {
                viewModel.onPickerOpened()
                try {
                    launcher.launch(arrayOf("text/*", "application/csv", "application/vnd.ms-excel", "application/octet-stream"))
                } catch (_: ActivityNotFoundException) {
                    viewModel.onPickerUnavailable()
                }
            }
        }
    }
}

@Composable
private fun ImportButton(state: ExpenseImportState, onOpen: () -> Unit) {
    val label = when (state) {
        ExpenseImportState.Picking, ExpenseImportState.Reading -> R.string.expense_import_reading
        ExpenseImportState.Saving -> R.string.expense_import_saving
        else -> R.string.expense_import_button
    }
    val message = when (state) {
        is ExpenseImportState.Saved -> stringResource(R.string.expense_import_saved, state.count)
        is ExpenseImportState.InvalidFile -> when (state.error) {
            CsvFileError.MISSING_HEADER -> stringResource(R.string.expense_import_header_error)
            CsvFileError.MALFORMED -> stringResource(R.string.expense_import_malformed, state.line)
            CsvFileError.TOO_LARGE -> stringResource(R.string.expense_import_too_large)
        }
        ExpenseImportState.ReadFailed -> stringResource(R.string.expense_import_read_failed)
        ExpenseImportState.PickerUnavailable -> stringResource(R.string.expense_export_picker_unavailable)
        else -> null
    }
    Column {
        OutlinedButton(enabled = label == R.string.expense_import_button, onClick = onOpen) {
            Text(stringResource(label))
        }
        if (message != null) {
            Text(message, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
        }
    }
}

@Composable
private fun ImportPreviewDialog(
    state: ExpenseImportState.Preview,
    onDismiss: () -> Unit,
    onConfirm: (Boolean) -> Unit
) {
    val preview = state.data
    var includeDuplicates by rememberSaveable { mutableStateOf(false) }
    val count = if (includeDuplicates) preview.validExpenses.size else preview.readyCount
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.expense_import_preview)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(
                        R.string.expense_import_counts, count, preview.invalidCount, preview.duplicateLines.size
                    )
                )
                if (preview.duplicateLines.isNotEmpty()) {
                    Row(
                        modifier = Modifier.toggleable(
                            value = includeDuplicates,
                            role = Role.Checkbox,
                            onValueChange = { includeDuplicates = it }
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Checkbox(checked = includeDuplicates, onCheckedChange = null)
                        Text(stringResource(R.string.expense_import_include_duplicates))
                    }
                }
                if (state.writeFailed) {
                    Text(
                        stringResource(R.string.expense_import_write_failed),
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }
                if (preview.rows.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier.heightIn(max = 250.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(preview.rows, key = { it.line }) { row ->
                            ImportPreviewRow(row, row.line in preview.duplicateLines)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (count > 0) {
                TextButton(onClick = { onConfirm(includeDuplicates) }) {
                    Text(stringResource(R.string.expense_import_confirm, count))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        }
    )
}

@Composable
private fun ImportPreviewRow(row: CsvImportRow, duplicate: Boolean) {
    when (row) {
        is CsvImportRow.Invalid -> {
            val explanation = when (row.error) {
                CsvRowError.COLUMN_COUNT -> R.string.expense_import_row_columns
                CsvRowError.DATE -> R.string.expense_import_row_date
                CsvRowError.TITLE -> R.string.expense_import_row_title
                CsvRowError.CATEGORY -> R.string.expense_import_row_category
                CsvRowError.AMOUNT -> R.string.expense_import_row_amount
            }
            Text(
                stringResource(R.string.expense_import_row_error, row.line, stringResource(explanation)),
                color = MaterialTheme.colorScheme.error
            )
        }
        is CsvImportRow.Valid -> {
            val expense = row.expense
            Text(
                stringResource(
                    R.string.expense_import_row,
                    expense.title, expense.purchaseDate.toString(), expense.category.displayName, expense.amount
                ),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (duplicate) Text(stringResource(R.string.expense_import_duplicate_line, row.line))
        }
    }
}
