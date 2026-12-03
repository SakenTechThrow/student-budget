package com.example.studentbudget.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.studentbudget.data.ExpenseCategory
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.studentbudget.data.settings.ExpenseSort
import com.example.studentbudget.ui.addexpense.ExpenseEditorScreen
import com.example.studentbudget.ui.expenses.categoryTotals
import com.example.studentbudget.ui.expenses.visibleExpenses
import com.example.studentbudget.ui.expenses.visibleExpenseTotal
import com.example.studentbudget.ui.expenses.hasActiveJournalFilters
import com.example.studentbudget.ui.expenses.copyExpenseDraft
import kotlinx.coroutines.launch
import com.example.studentbudget.ui.details.ExpenseDetailsScreen
import com.example.studentbudget.ui.exchange.ExchangeRatesRoute
import com.example.studentbudget.ui.exchange.ExchangeRatesViewModel
import com.example.studentbudget.ui.expenses.ExpenseListItem
import com.example.studentbudget.ui.expenses.ExpenseListScreen
import com.example.studentbudget.ui.expenses.CurrentBudgetCards
import com.example.studentbudget.ui.export.ExpenseExportViewModel
import com.example.studentbudget.ui.export.rememberExpenseExportAction
import com.example.studentbudget.ui.importcsv.ExpenseImportViewModel
import com.example.studentbudget.ui.importcsv.rememberExpenseImportAction
import com.example.studentbudget.ui.profile.ProfileScreen
import com.example.studentbudget.ui.statistics.StatisticsScreen
import com.example.studentbudget.viewmodel.BudgetViewModel
import java.time.YearMonth

@Composable
internal fun BudgetNavHost(
    viewModel: BudgetViewModel,
    expenseExportViewModel: ExpenseExportViewModel,
    expenseImportViewModel: ExpenseImportViewModel,
    exchangeRatesViewModel: () -> ExchangeRatesViewModel
) {
    val navController = rememberNavController()
    // Keep the journal selection at the host so Statistics can set both filters together.
    var categoryName by rememberSaveable { mutableStateOf<String?>(null) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var monthKey by rememberSaveable { mutableStateOf<String?>(null) }
    var drillDownRevision by rememberSaveable { mutableStateOf(0) }
    val entry by navController.currentBackStackEntryAsState()
    val tab = BudgetTab.entries.firstOrNull { it.route == entry?.destination?.route }
    Scaffold(
        bottomBar = {
            if (tab != null) {
                BudgetBottomBar(tab) { target ->
                    navController.navigate(target.route) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
        }
    ) { insets ->
        NavHost(
            navController = navController,
            startDestination = BudgetRoutes.EXPENSES,
            modifier = Modifier.padding(insets).consumeWindowInsets(insets)
        ) {
            composable(BudgetRoutes.EXPENSES) {
                val expenses by viewModel.expenses.collectAsStateWithLifecycle()
                val summaries by viewModel.monthlyStatistics.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                val deletedExpense by viewModel.deletedExpense.collectAsStateWithLifecycle()
                val selectedCategory = ExpenseCategory.entries.firstOrNull { it.displayName == categoryName }
                val selectedMonth = monthKey?.let { runCatching { YearMonth.parse(it) }.getOrNull() }
                val availableMonths = expenses.map { YearMonth.from(it.purchaseDate) }.distinct().sortedDescending()
                val visible = visibleExpenses(
                    expenses, selectedCategory, settings.expenseSort, searchQuery, selectedMonth
                )
                val summary = categoryTotals(expenses, selectedMonth).mapKeys { it.key.displayName }
                val scope = rememberCoroutineScope()
                val exportAction = rememberExpenseExportAction(expenseExportViewModel)
                val importAction = rememberExpenseImportAction(expenseImportViewModel)
                ExpenseListScreen(
                    expenses = visible.map { expense ->
                        ExpenseListItem(expense.id, expense.title, expense.amount, expense.category.displayName)
                    },
                    onAddExpense = {
                        navController.navigate(BudgetRoutes.ADD_EXPENSE) { launchSingleTop = true }
                    },
                    onExpenseClick = { expenseId ->
                        navController.navigate(BudgetRoutes.expenseDetails(expenseId)) {
                            launchSingleTop = true
                        }
                    },
                    total = visibleExpenseTotal(visible),
                    categorySummary = summary,
                    selectedCategory = categoryName,
                    onCategorySelected = { categoryName = it },
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    selectedMonth = selectedMonth,
                    availableMonths = availableMonths,
                    onMonthSelected = { monthKey = it?.toString() },
                    isDatabaseEmpty = expenses.isEmpty(),
                    filtersActive = hasActiveJournalFilters(
                        searchQuery, selectedCategory, selectedMonth, settings.expenseSort
                    ),
                    onResetFilters = {
                        searchQuery = ""
                        categoryName = null
                        monthKey = null
                        scope.launch { viewModel.setExpenseSort(ExpenseSort.NEWEST_FIRST) }
                    },
                    deletedExpenseId = deletedExpense?.id,
                    deletedExpenseTitle = deletedExpense?.title,
                    onUndoDelete = { scope.launch { viewModel.undoDelete() } },
                    onDismissUndo = { viewModel.dismissUndo() },
                    sort = settings.expenseSort,
                    onSortChange = { sort: ExpenseSort -> scope.launch { viewModel.setExpenseSort(sort) } },
                    drillDownRevision = drillDownRevision,
                    monthlyBudget = { CurrentBudgetCards(summaries.month, summaries.current, settings) },
                    csvActions = {
                        Column {
                            exportAction()
                            importAction()
                        }
                    }
                )
            }
            composable(BudgetRoutes.STATISTICS) {
                val summaries by viewModel.monthlyStatistics.collectAsStateWithLifecycle()
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                StatisticsScreen(summaries, settings) { month, category ->
                    drillDownRevision++
                    monthKey = month.toString()
                    categoryName = category.displayName
                    searchQuery = ""
                    navController.navigate(BudgetRoutes.EXPENSES) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            }
            composable(BudgetRoutes.PROFILE) {
                val settings by viewModel.settings.collectAsStateWithLifecycle()
                ProfileScreen(
                    settings = settings,
                    onSaveName = viewModel.settingsRepository::setProfileName,
                    onSaveTheme = viewModel.settingsRepository::setTheme,
                    onSaveLimit = viewModel.settingsRepository::setMonthlyLimit,
                    onSaveCategoryLimit = viewModel.settingsRepository::setCategoryLimit
                )
            }
            composable(BudgetRoutes.EXCHANGE_RATES) {
                ExchangeRatesRoute(exchangeRatesViewModel())
            }
            composable(BudgetRoutes.ADD_EXPENSE) {
                val categories = ExpenseCategory.entries.associateBy(ExpenseCategory::displayName)
                ExpenseEditorScreen(
                    expense = null,
                    categories = categories.keys.toList(),
                    onSave = { title, amount, categoryName, date ->
                        val category = categories[categoryName]
                        if (category == null) "Choose a category"
                        else viewModel.addExpense(title, amount.toString(), category, date)
                    },
                    onBack = { navController.popBackStack(BudgetRoutes.EXPENSES, inclusive = false) }
                )
            }
            composable(
                route = BudgetRoutes.EXPENSE_DETAILS,
                arguments = listOf(navArgument(BudgetRoutes.EXPENSE_ID) { type = NavType.IntType })
            ) { entry ->
                val expenseId = entry.arguments?.getInt(BudgetRoutes.EXPENSE_ID)
                val expenses by viewModel.expenses.collectAsStateWithLifecycle()
                ExpenseDetailsScreen(
                    expense = expenses.firstOrNull { it.id == expenseId },
                    onBack = { navController.popBackStack(BudgetRoutes.EXPENSES, inclusive = false) },
                    onEdit = {
                        if (expenseId != null) navController.navigate(BudgetRoutes.editExpense(expenseId))
                    },
                    onCopy = {
                        if (expenseId != null) navController.navigate(BudgetRoutes.copyExpense(expenseId))
                    },
                    onDelete = {
                        if (expenseId != null) viewModel.deleteExpense(expenseId) else false
                    }
                )
            }
            composable(
                route = BudgetRoutes.COPY_EXPENSE,
                arguments = listOf(navArgument(BudgetRoutes.EXPENSE_ID) { type = NavType.IntType })
            ) { entry ->
                val expenseId = entry.arguments?.getInt(BudgetRoutes.EXPENSE_ID)
                val expenses by viewModel.expenses.collectAsStateWithLifecycle()
                val original = expenses.firstOrNull { it.id == expenseId }
                if (original == null) {
                    androidx.compose.material3.Text("Expense not found")
                } else {
                    val categories = ExpenseCategory.entries.associateBy(ExpenseCategory::displayName)
                    ExpenseEditorScreen(
                        expense = copyExpenseDraft(original),
                        categories = categories.keys.toList(),
                        onSave = { title, amount, categoryName, date ->
                            val category = categories[categoryName]
                            if (category == null) "Choose a category"
                            else viewModel.addExpense(title, amount.toString(), category, date)
                        },
                        onBack = { navController.popBackStack(BudgetRoutes.EXPENSES, inclusive = false) },
                        isCopy = true
                    )
                }
            }
            composable(
                route = BudgetRoutes.EDIT_EXPENSE,
                arguments = listOf(navArgument(BudgetRoutes.EXPENSE_ID) { type = NavType.IntType })
            ) { entry ->
                val expenseId = entry.arguments?.getInt(BudgetRoutes.EXPENSE_ID)
                val expenses by viewModel.expenses.collectAsStateWithLifecycle()
                val expense = expenses.firstOrNull { it.id == expenseId }
                if (expense == null) {
                    androidx.compose.material3.Text("Expense not found")
                } else {
                    val categories = ExpenseCategory.entries.associateBy(ExpenseCategory::displayName)
                    ExpenseEditorScreen(
                        expense = expense,
                        categories = categories.keys.toList(),
                        onSave = { title, amount, categoryName, date ->
                            val category = categories[categoryName]
                            if (category == null) "Choose a category"
                            else viewModel.updateExpense(
                                expense.copy(
                                    title = title,
                                    amount = amount,
                                    category = category,
                                    purchaseDate = date
                                )
                            )
                        },
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }
    }
}
