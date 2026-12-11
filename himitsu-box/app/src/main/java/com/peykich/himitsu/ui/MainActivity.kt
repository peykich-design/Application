package com.peykich.himitsu.ui

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableIntStateOf
import com.peykich.himitsu.box.BoxResult
import com.peykich.himitsu.box.BoxSetup
import com.peykich.himitsu.personal.BoxClient
import com.peykich.himitsu.shared.Profiles

/**
 * 個人側でも箱側でも起動される画面。
 * - 個人側：ホームと診断（操作の担当）
 * - 箱側：箱側の初期化をやり直し、その結果を表示するだけ（個人側から「箱側を開く」で起動される）
 */
class MainActivity : ComponentActivity() {
    /** onResume のたびに増やす。画面側はこれを見て箱の状態を読み直す。 */
    private val resumeCount = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val boxSide = Profiles.isBoxSide(this)
        val setupResult: BoxResult? = if (boxSide) BoxSetup.ensure(this, reason = "箱側の画面を開いた") else null
        val client = BoxClient(applicationContext, activityResultRegistry)
        setContent {
            HimitsuTheme {
                if (boxSide) {
                    BoxSideScreen(initial = setupResult!!)
                } else {
                    PersonalApp(client = client, resumeCount = resumeCount.intValue)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        resumeCount.intValue++
    }
}
