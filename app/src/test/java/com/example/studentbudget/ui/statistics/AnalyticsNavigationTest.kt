package com.example.studentbudget.ui.statistics

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.studentbudget.data.ExpenseCategory
import com.example.studentbudget.data.ExpenseRepository
import com.example.studentbudget.data.FakeExpenseDao
import com.example.studentbudget.data.exchange.ExchangeRateCache
import com.example.studentbudget.data.exchange.ExchangeRatesRepository
import com.example.studentbudget.data.settings.SettingsRepository
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.example.studentbudget.ui.exchange.ExchangeRatesViewModel
import com.example.studentbudget.ui.export.ExpenseExportViewModel
import com.example.studentbudget.ui.importcsv.ExpenseImportViewModel
import com.example.studentbudget.ui.navigation.BudgetNavHost
import com.example.studentbudget.ui.theme.StudentBudgetTheme
import com.example.studentbudget.viewmodel.BudgetViewModel
import java.io.File
import java.time.YearMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Runs the actual navigation and Compose screens without needing a connected device. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class AnalyticsNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    @get:Rule val folder = TemporaryFolder()
    private val job = SupervisorJob()
    private val month = YearMonth.now()
    private lateinit var viewModel: BudgetViewModel
    private lateinit var exportViewModel: ExpenseExportViewModel
    private lateinit var importViewModel: ExpenseImportViewModel

    @Before
    fun launchBudget() = runBlocking {
        val repository = ExpenseRepository(FakeExpenseDao())
        repository.addExpense("Lunch", 800, ExpenseCategory.FOOD, month.atDay(1))
        repository.addExpense("Bus", 1_200, ExpenseCategory.TRANSPORT, month.atDay(2))
        repository.addExpense("Dinner", 900, ExpenseCategory.FOOD, month.minusMonths(1).atEndOfMonth())
        val settings = SettingsRepository(PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job),
            produceFile = { File(folder.root, "ui.preferences_pb") }
        ))
        settings.setProfileName("Aidyn Kerembek")
        settings.setMonthlyLimit(2_500)
        settings.setCategoryLimit(ExpenseCategory.FOOD, 1_000)
        viewModel = BudgetViewModel(repository, settings)
        val resolver = compose.activity.contentResolver
        exportViewModel = ExpenseExportViewModel(repository, resolver, SavedStateHandle())
        importViewModel = ExpenseImportViewModel(repository, resolver)
        val exchangeCache = ExchangeRateCache(PreferenceDataStoreFactory.create(
            scope = CoroutineScope(Dispatchers.IO + job),
            produceFile = { File(folder.root, "exchange.preferences_pb") }
        ))
        val exchangeRepository = ExchangeRatesRepository(cache = exchangeCache) { emptyList() }
        compose.setContent {
            StudentBudgetTheme {
                BudgetNavHost(viewModel, exportViewModel, importViewModel) {
                    ExchangeRatesViewModel(exchangeRepository)
                }
            }
        }
        compose.waitUntil(5_000) { viewModel.settings.value.monthlyLimit == 2_500L }
        compose.waitForIdle()
    }

    @After fun closeStore() = runBlocking {
        if (::viewModel.isInitialized) viewModel.viewModelScope.cancel()
        if (::exportViewModel.isInitialized) exportViewModel.viewModelScope.cancel()
        if (::importViewModel.isInitialized) importViewModel.viewModelScope.cancel()
        job.cancelAndJoin()
    }

    @Test
    fun currentMonthCategoryClearsOldSearchAndMatchesStatistics() {
        screenList().performScrollToNode(hasText("Search expenses"))
        compose.onNodeWithText("Search expenses").performTextInput("no matching purchase")
        compose.onNodeWithText("Statistics").performClick()
        compose.onNodeWithText("Spent 1 100 ₸ more than last month.").assertIsDisplayed()
        screenshot("statistics-comparison")
        screenList().performScrollToNode(hasText("Remaining: 200 ₸"))
        compose.onNodeWithText("Remaining: 200 ₸").assertIsDisplayed()
        compose.onAllNodesWithText("At least 80% of this monthly limit used.")
            .onLast().performScrollTo().assertIsDisplayed()
        screenshot("category-budgets")
        screenList().performScrollToNode(hasText("Spending by category"))
        screenList().performScrollToNode(hasText("Food") and hasClickAction())
        compose.onNode(hasText("Food") and hasClickAction()).performClick()
        screenList().performScrollToNode(hasText("Lunch"))
        compose.onNodeWithText("Lunch").assertIsDisplayed()
        compose.onNodeWithText("1 expense shown").assertIsDisplayed()
        screenshot("filtered-expenses")
        screenList().performScrollToNode(hasText("Food · 800 ₸"))
        compose.onNodeWithText("Food · 800 ₸").assertIsDisplayed()
        screenList().performScrollToNode(hasText("Export CSV"))
        compose.onNodeWithText("Export CSV").assertIsDisplayed()
        screenList().performScrollToNode(hasText("Import CSV"))
        compose.onNodeWithText("Import CSV").assertIsDisplayed()
        screenList().performScrollToNode(hasText("Lunch"))
        compose.onNodeWithText("Lunch").performClick()
        compose.onNodeWithText("Back").performClick()
        compose.onNodeWithText("Lunch").assertIsDisplayed()
        screenList().performScrollToNode(hasText(month.toString()))
        compose.onNodeWithText(month.toString()).assertIsDisplayed()
    }

    @Test
    fun previousMonthCategoryUsesPurchaseMonthAndProfileShowsSavedLimit() {
        compose.onNodeWithText("Statistics").performClick()
        compose.onNodeWithText("Last month").performClick()
        screenList().performScrollToNode(hasText("Spending by category"))
        screenList().performScrollToNode(hasText("Food") and hasClickAction())
        screenshot("statistics-previous-month")
        compose.onNode(hasText("Food") and hasClickAction()).performClick()
        screenList().performScrollToNode(hasText("Dinner"))
        compose.onNodeWithText("Dinner").assertIsDisplayed()
        compose.onNodeWithText("1 expense shown").assertIsDisplayed()
        screenList().performScrollToNode(hasText("Food · 900 ₸"))
        compose.onNodeWithText("Food · 900 ₸").assertIsDisplayed()
        compose.onNodeWithText("Profile").performClick()
        screenshot("profile")
        screenList().performScrollToNode(hasText("Food monthly limit (₸)"))
        compose.onNodeWithText("1000").assertIsDisplayed()
        screenshot("profile-category-limits")
    }

    private fun screenList() = compose.onNode(
        SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)
    )

    private fun screenshot(name: String) {
        // Documentation captures are optional and never alter production data.
        val directory = System.getProperty("studentbudget.screenshots") ?: return
        val file = File(directory, "$name.png")
        file.parentFile?.mkdirs()
        compose.runOnIdle {
            val view = compose.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            file.outputStream().use { output ->
                check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, output))
            }
            bitmap.recycle()
        }
    }
}
