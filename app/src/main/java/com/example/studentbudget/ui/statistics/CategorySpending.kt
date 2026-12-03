package com.example.studentbudget.ui.statistics

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import com.example.studentbudget.data.ExpenseCategory
import com.example.studentbudget.ui.expenses.formatTenge

@Composable
internal fun CategorySpending(category: ExpenseCategory, amount: Long, total: Long, onClick: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().clickable(
            role = Role.Button,
            onClickLabel = "Show ${category.displayName} expenses",
            onClick = onClick
        ).padding(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(category.displayName)
            Text(formatTenge(amount), style = MaterialTheme.typography.labelLarge)
        }
        LinearProgressIndicator(
            progress = { if (total > 0) (amount.toDouble() / total).toFloat().coerceIn(0f, 1f) else 0f },
            modifier = Modifier.fillMaxWidth()
        )
    }
}
