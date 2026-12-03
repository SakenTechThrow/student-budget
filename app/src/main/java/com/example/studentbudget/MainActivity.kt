package com.example.studentbudget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.luminance
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.studentbudget.data.ExpenseRepository
import com.example.studentbudget.data.local.BudgetDatabase
import com.example.studentbudget.data.settings.SettingsRepository
import com.example.studentbudget.ui.exchange.ExchangeRatesViewModel
import com.example.studentbudget.ui.export.ExpenseExportViewModel
import com.example.studentbudget.ui.importcsv.ExpenseImportViewModel
import com.example.studentbudget.ui.navigation.BudgetNavHost
import com.example.studentbudget.ui.theme.StudentBudgetTheme
import com.example.studentbudget.viewmodel.BudgetViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = ExpenseRepository(BudgetDatabase.getInstance(applicationContext).expenseDao())
        val factory = viewModelFactory {
            initializer {
                BudgetViewModel(
                    repository = repository,
                    settingsRepository = SettingsRepository(applicationContext)
                )
            }
            initializer {
                ExpenseExportViewModel(
                    repository = repository,
                    resolver = applicationContext.contentResolver,
                    savedState = createSavedStateHandle()
                )
            }
            initializer {
                ExpenseImportViewModel(repository, applicationContext.contentResolver)
            }
        }
        val provider = ViewModelProvider(this, factory)
        val viewModel = provider[BudgetViewModel::class.java]
        val expenseExportViewModel = provider[ExpenseExportViewModel::class.java]
        val expenseImportViewModel = provider[ExpenseImportViewModel::class.java]
        val exchangeRatesViewModel by lazy {
            val ratesFactory = ExchangeRatesViewModel.factory(applicationContext)
            ViewModelProvider(this, ratesFactory)[ExchangeRatesViewModel::class.java]
        }
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            StudentBudgetTheme(theme = settings.theme) {
                val lightBackground = MaterialTheme.colorScheme.background.luminance() > 0.5f
                SideEffect {
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = lightBackground
                        isAppearanceLightNavigationBars = lightBackground
                    }
                }
                BudgetNavHost(viewModel, expenseExportViewModel, expenseImportViewModel) { exchangeRatesViewModel }
            }
        }
    }
}
