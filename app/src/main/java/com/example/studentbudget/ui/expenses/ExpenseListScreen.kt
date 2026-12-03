package com.example.studentbudget.ui.expenses

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.studentbudget.data.settings.ExpenseSort
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.studentbudget.R
import java.time.YearMonth

@Composable
fun ExpenseListScreen(
    expenses: List<ExpenseListItem>,
    onAddExpense: () -> Unit,
    onExpenseClick: (Int) -> Unit,
    total: Long = expenses.sumOf { it.amount.toLong() },
    categorySummary: Map<String, Long> = emptyMap(),
    selectedCategory: String? = null,
    onCategorySelected: (String?) -> Unit = {},
    sort: ExpenseSort = ExpenseSort.NEWEST_FIRST,
    onSortChange: (ExpenseSort) -> Unit = {},
    csvActions: (@Composable () -> Unit)? = null,
    query: String = "",
    onQueryChange: (String) -> Unit = {},
    selectedMonth: YearMonth? = null,
    availableMonths: List<YearMonth> = emptyList(),
    onMonthSelected: (YearMonth?) -> Unit = {},
    isDatabaseEmpty: Boolean = expenses.isEmpty(),
    filtersActive: Boolean = false,
    onResetFilters: () -> Unit = {},
    deletedExpenseId: Int? = null,
    deletedExpenseTitle: String? = null,
    onUndoDelete: () -> Unit = {},
    onDismissUndo: () -> Unit = {},
    monthlyBudget: (@Composable () -> Unit)? = null,
    drillDownRevision: Int = 0
) {
    val listState = key(drillDownRevision) { rememberLazyListState() }
    val snackbarHostState = remember { SnackbarHostState() }
    val deletedMessage = stringResource(
        R.string.expense_deleted,
        deletedExpenseTitle.orEmpty()
    )
    val undoLabel = stringResource(R.string.undo)
    LaunchedEffect(deletedExpenseId) {
        if (deletedExpenseId != null && deletedExpenseTitle != null) {
            val result = snackbarHostState.showSnackbar(
                message = deletedMessage,
                actionLabel = undoLabel,
                withDismissAction = true,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) onUndoDelete()
            else onDismissUndo()
        }
    }
    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { insets ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(insets),
            contentPadding = PaddingValues(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    stringResource(R.string.app_name),
                    modifier = Modifier.semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium
                )
            }
            item { TotalSpentCard(total) }
            if (monthlyBudget != null) item { monthlyBudget() }
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.search_expenses)) },
                    singleLine = true
                )
            }
            item {
                var monthMenuOpen by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { monthMenuOpen = true }) {
                    Text(selectedMonth?.toString() ?: stringResource(R.string.all_months))
                }
                DropdownMenu(expanded = monthMenuOpen, onDismissRequest = { monthMenuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.all_months)) },
                        onClick = { onMonthSelected(null); monthMenuOpen = false }
                    )
                    availableMonths.forEach { month ->
                        DropdownMenuItem(
                            text = { Text(month.toString()) },
                            onClick = { onMonthSelected(month); monthMenuOpen = false }
                        )
                    }
                }
            }
            if (categorySummary.isNotEmpty()) {
                item {
                    Text("Categories", style = MaterialTheme.typography.titleMedium)
                }
                item {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategory == null,
                            onClick = { onCategorySelected(null) },
                            label = { Text("All") }
                        )
                        categorySummary.forEach { (category, amount) ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { onCategorySelected(category) },
                                label = { Text("$category · ${formatTenge(amount)}") }
                            )
                        }
                    }
                }
            }
            item {
                androidx.compose.material3.TextButton(
                    onClick = onResetFilters,
                    enabled = filtersActive
                ) {
                    Text(stringResource(R.string.clear_filters))
                }
            }
            item {
                var sortMenuOpen by remember { mutableStateOf(false) }
                OutlinedButton(onClick = { sortMenuOpen = true }) {
                    Text(if (sort == ExpenseSort.NEWEST_FIRST) "Newest first" else "Highest amount first")
                }
                DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                    ExpenseSort.entries.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(if (option == ExpenseSort.NEWEST_FIRST) "Newest first"
                                     else "Highest amount first")
                            },
                            onClick = {
                                sortMenuOpen = false
                                onSortChange(option)
                            }
                        )
                    }
                }
            }
            item {
                Button(onClick = onAddExpense) {
                    Text(stringResource(R.string.add_expense))
                }
            }
            if (csvActions != null) item { csvActions() }
            item { Text(pluralStringResource(R.plurals.visible_expenses_count, expenses.size, expenses.size)) }
            if (expenses.isEmpty()) {
                item {
                    Text(
                        if (isDatabaseEmpty) stringResource(R.string.no_expenses)
                        else stringResource(R.string.no_matching_expenses),
                        style = MaterialTheme.typography.bodyLarge
                    )
                }
            }
            items(expenses, key = { expense -> expense.id }) { expense ->
                ExpenseCard(expense, onClick = { onExpenseClick(expense.id) })
            }
        }
    }
}
