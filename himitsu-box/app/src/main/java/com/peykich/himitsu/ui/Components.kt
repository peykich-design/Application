package com.peykich.himitsu.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.peykich.himitsu.personal.DiagStatus

@Composable
fun SectionCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
fun statusColor(status: DiagStatus): Color {
    val dark = isSystemInDarkTheme()
    return when (status) {
        DiagStatus.SUCCESS -> if (dark) HimitsuColors.SuccessDark else HimitsuColors.Success
        DiagStatus.FAILURE, DiagStatus.ERROR -> if (dark) HimitsuColors.FailureDark else HimitsuColors.Failure
        DiagStatus.CHECK -> if (dark) HimitsuColors.CheckDark else HimitsuColors.Check
        DiagStatus.RUNNING -> MaterialTheme.colorScheme.primary
        DiagStatus.NOT_RUN -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

/** 「項目: 値」の詳細行 */
@Composable
fun DetailLine(key: String, value: String) {
    Row(Modifier.padding(vertical = 1.dp)) {
        Text("・$key", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
        Spacer(Modifier.width(6.dp))
        Text(
            value,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
