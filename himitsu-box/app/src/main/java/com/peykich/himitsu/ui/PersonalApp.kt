package com.peykich.himitsu.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.peykich.himitsu.box.BoxController
import com.peykich.himitsu.personal.BoxClient
import com.peykich.himitsu.personal.Diagnostics
import com.peykich.himitsu.personal.PersonalProfiles
import kotlinx.coroutines.launch

private enum class Screen { HOME, DIAGNOSTICS }

/** 個人側の画面のまとめ役。M1 はホーム（箱の状態と作成）と診断だけ。 */
@Composable
fun PersonalApp(client: BoxClient, resumeCount: Int) {
    val context = LocalContext.current
    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
    val diagnostics = remember { Diagnostics(context.applicationContext, client) }

    BackHandler(enabled = screen != Screen.HOME) { screen = Screen.HOME }

    when (screen) {
        Screen.HOME -> HomeScreen(client, resumeCount, onOpenDiagnostics = { screen = Screen.DIAGNOSTICS })
        Screen.DIAGNOSTICS -> DiagnosticsScreen(diagnostics, onBack = { screen = Screen.HOME })
    }
}

@Composable
private fun HomeScreen(client: BoxClient, resumeCount: Int, onOpenDiagnostics: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refresh by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf("") }
    // resumeCount と refresh が変わるたびに読み直す（作成画面から戻ったときなど）
    val box = remember(resumeCount, refresh) { runCatching { PersonalProfiles.boxUser(context) }.getOrNull() }

    Scaffold { inner ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(inner)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text("ひみつ箱", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(
                "診断版（M1）です。まず診断を順番に実行して、この端末で仕事用プロファイルが使えるかを確かめてください。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            SectionCard {
                Text("箱の状態", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(6.dp))
                if (box != null) {
                    Text("箱があります（$box）")
                } else {
                    Text("まだ箱がありません")
                    Spacer(Modifier.height(12.dp))
                    Button(
                        enabled = !busy,
                        onClick = {
                            busy = true
                            notice = ""
                            scope.launch {
                                notice = try {
                                    val code = client.provision()
                                    if (PersonalProfiles.boxUser(context) != null) "箱ができました"
                                    else "作成画面が閉じました（resultCode=$code）。箱がまだ見えないときは診断の 3 を実行してください"
                                } catch (e: Exception) {
                                    BoxController.describe(e)
                                }
                                busy = false
                                refresh++
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("箱を作る") }
                }
                if (notice.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(notice, style = MaterialTheme.typography.bodySmall)
                }
            }
            OutlinedButton(onClick = onOpenDiagnostics, modifier = Modifier.fillMaxWidth()) { Text("診断を開く") }
            Text(
                "アプリのクローン・ロック・解錠の画面は、診断の結果を見てから作ります（M2）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
