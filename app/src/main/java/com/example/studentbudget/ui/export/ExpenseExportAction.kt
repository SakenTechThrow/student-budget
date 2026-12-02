package com.example.studentbudget.ui.export

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.studentbudget.R
import com.example.studentbudget.data.export.ExportPeriod

@Composable
internal fun rememberExpenseExportAction(viewModel: ExpenseExportViewModel): @Composable () -> Unit {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Keep the launcher registered even when the action scrolls out of the lazy list.
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv"),
        onResult = viewModel::onDestinationSelected
    )
    LaunchedEffect(state) {
        val request = (state as? ExpenseExportState.ChooseDestination)?.request ?: return@LaunchedEffect
        viewModel.onPickerLaunched(request)
        try {
            launcher.launch(request.fileName)
        } catch (_: ActivityNotFoundException) {
            viewModel.onPickerUnavailable()
        }
    }

    return remember(state, viewModel) {
        @Composable { ExpenseExportAction(state, viewModel::prepare) }
    }
}

@Composable
private fun ExpenseExportAction(state: ExpenseExportState, onPeriodSelected: (ExportPeriod) -> Unit) {
    var showPeriods by rememberSaveable { mutableStateOf(false) }
    val button = when (state) {
        ExpenseExportState.Preparing,
        is ExpenseExportState.ChooseDestination,
        ExpenseExportState.WaitingForDestination -> R.string.expense_export_preparing
        ExpenseExportState.Saving -> R.string.expense_export_saving
        else -> R.string.expense_export_button
    }
    val message = when (state) {
        ExpenseExportState.NothingToExport -> R.string.expense_export_empty
        ExpenseExportState.Saved -> R.string.expense_export_saved
        ExpenseExportState.ReadFailed -> R.string.expense_export_read_failed
        ExpenseExportState.WriteFailed -> R.string.expense_export_write_failed
        ExpenseExportState.PickerUnavailable -> R.string.expense_export_picker_unavailable
        else -> null
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box {
            OutlinedButton(
                enabled = button == R.string.expense_export_button,
                onClick = { showPeriods = true }
            ) {
                Text(stringResource(button))
            }
            DropdownMenu(expanded = showPeriods, onDismissRequest = { showPeriods = false }) {
                ExportPeriod.entries.forEach { period ->
                    val label = when (period) {
                        ExportPeriod.ALL -> R.string.expense_export_all
                        ExportPeriod.THIS_MONTH -> R.string.expense_export_this_month
                        ExportPeriod.LAST_MONTH -> R.string.expense_export_last_month
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(label)) },
                        onClick = {
                            showPeriods = false
                            onPeriodSelected(period)
                        }
                    )
                }
            }
        }
        if (message != null) {
            Text(
                stringResource(message),
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}
