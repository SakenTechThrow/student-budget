package com.example.studentbudget.ui.expenses

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.studentbudget.data.settings.BudgetSettings
import com.example.studentbudget.ui.profile.MonthlyBudget
import com.example.studentbudget.ui.profile.categoryBudgets
import com.example.studentbudget.ui.statistics.MonthlyStatistics
import java.time.YearMonth

@Composable
internal fun CurrentBudgetCards(month: YearMonth, statistics: MonthlyStatistics, settings: BudgetSettings) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("Budgets · $month", modifier = Modifier.semantics { heading() })
        MonthlyBudgetCard(MonthlyBudget(statistics.total, settings.monthlyLimit))
        statistics.categoryBudgets(settings.categoryLimits).forEach { entry ->
            MonthlyBudgetCard(entry.budget, "${entry.category.displayName} budget")
        }
    }
}
