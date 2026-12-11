package com.peykich.himitsu.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.peykich.himitsu.box.BoxResult
import com.peykich.himitsu.box.BoxSetup
import com.peykich.himitsu.personal.DiagStatus
import com.peykich.himitsu.shared.AppLog

/** 箱側（仕事用プロファイルの中）で開いたときの画面。初期化の結果と箱側のログを見せるだけ。 */
@Composable
fun BoxSideScreen(initial: BoxResult) {
    val context = LocalContext.current
    var result by remember { mutableStateOf(initial) }
    var log by remember { mutableStateOf(AppLog.ring.dump()) }

    Scaffold { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("箱の中のひみつ箱", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text(
                "これは箱（仕事用プロファイル）の中で動いている管理役です。操作は個人側のひみつ箱から行ってください。",
                style = MaterialTheme.typography.bodyMedium,
            )
            SectionCard {
                Text(
                    "初期化：${if (result.ok) "成功" else "失敗"}",
                    color = statusColor(if (result.ok) DiagStatus.SUCCESS else DiagStatus.FAILURE),
                    fontWeight = FontWeight.Bold,
                )
                Text(result.message, style = MaterialTheme.typography.bodyMedium)
                result.detail.forEach { (k, v) -> DetailLine(k, v) }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        result = BoxSetup.ensure(context, reason = "箱側の画面でやり直し", force = true)
                        log = AppLog.ring.dump()
                    },
                    modifier = Modifier.fillMaxWidth(),
                ) { Text("初期化をやり直す") }
            }
            SectionCard {
                Text("箱側のログ", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(6.dp))
                Text(log.ifEmpty { "（空）" }, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
