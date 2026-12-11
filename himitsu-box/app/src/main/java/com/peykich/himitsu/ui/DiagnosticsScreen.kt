package com.peykich.himitsu.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.peykich.himitsu.personal.DiagItem
import com.peykich.himitsu.personal.DiagResult
import com.peykich.himitsu.personal.DiagStatus
import com.peykich.himitsu.personal.Diagnostics
import com.peykich.himitsu.personal.PersonalProfiles
import com.peykich.himitsu.shared.AppLog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsScreen(diagnostics: Diagnostics, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("診断") },
                navigationIcon = { TextButton(onClick = onBack) { Text("戻る") } },
                actions = {
                    TextButton(
                        enabled = !running,
                        onClick = {
                            running = true
                            scope.launch {
                                val text = try {
                                    diagnostics.buildReport()
                                } catch (e: Exception) {
                                    AppLog.e("診断結果の作成に失敗", e)
                                    "診断結果を作れませんでした: ${e.message}\n\n${AppLog.ring.dump()}"
                                }
                                running = false
                                val send = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "ひみつ箱 診断結果")
                                    putExtra(Intent.EXTRA_TEXT, text)
                                }
                                context.startActivity(Intent.createChooser(send, "診断結果を共有"))
                            }
                        },
                    ) { Text("ログを共有") }
                },
            )
        },
    ) { inner ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(inner),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                SectionCard {
                    Text("テストに使うアプリ（5〜11）", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = diagnostics.testPackage.value,
                            onValueChange = { diagnostics.testPackage.value = it },
                            label = { Text("パッケージ名") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        OutlinedButton(onClick = { picking = true }) { Text("選ぶ") }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "電卓などの小さなアプリがおすすめです。上から順に実行してください。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            items(diagnostics.items, key = { it.no }) { item ->
                DiagItemCard(
                    item = item,
                    result = diagnostics.results[item.no] ?: DiagResult.NotRun,
                    enabled = !running,
                    onRun = { action ->
                        running = true
                        scope.launch {
                            diagnostics.run(item, action)
                            running = false
                        }
                    },
                )
            }
        }
    }

    if (picking) {
        AppPickerDialog(
            onPick = { diagnostics.testPackage.value = it; picking = false },
            onDismiss = { picking = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DiagItemCard(
    item: DiagItem,
    result: DiagResult,
    enabled: Boolean,
    onRun: (com.peykich.himitsu.personal.DiagAction) -> Unit,
) {
    SectionCard {
        Text("${item.no}. ${item.title}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(4.dp))
        Text(item.description, style = MaterialTheme.typography.bodySmall)
        item.guide?.let {
            Spacer(Modifier.height(4.dp))
            Text("確認方法：$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.tertiary)
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item.actions.forEach { action ->
                Button(enabled = enabled, onClick = { onRun(action) }) { Text(action.label) }
            }
        }
        if (result.status != DiagStatus.NOT_RUN) {
            Spacer(Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(Modifier.height(8.dp))
            val time = result.elapsedMs?.let { "（${it}ms）" } ?: ""
            val action = if (result.action.isNotEmpty()) "［${result.action}］" else ""
            Text(
                "${result.status.label}$action$time",
                color = statusColor(result.status),
                fontWeight = FontWeight.Bold,
            )
            if (result.message.isNotEmpty()) {
                Text(result.message, style = MaterialTheme.typography.bodyMedium)
            }
            result.detail.forEach { (k, v) -> DetailLine(k, v) }
        }
    }
}

/** 個人側でランチャーに出るアプリから、テスト対象を選ぶ。 */
@Composable
private fun AppPickerDialog(onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val apps = remember {
        runCatching {
            PersonalProfiles.personalLauncherApps(context).map { it.label.toString() to it.applicationInfo.packageName }
        }.getOrElse { emptyList() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("アプリを選ぶ") },
        text = {
            if (apps.isEmpty()) {
                Text("アプリの一覧を取得できませんでした")
            } else {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(apps, key = { it.second }) { (label, pkg) ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clickable { onPick(pkg) }
                                .padding(vertical = 8.dp),
                        ) {
                            Text(label)
                            Text(pkg, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("閉じる") } },
    )
}
