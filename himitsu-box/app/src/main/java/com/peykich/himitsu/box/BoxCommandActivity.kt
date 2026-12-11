package com.peykich.himitsu.box

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.os.SystemClock
import com.peykich.himitsu.shared.AppLog
import com.peykich.himitsu.shared.BoxProtocol
import com.peykich.himitsu.shared.BoxProtocol.Command
import com.peykich.himitsu.shared.CallerCheck

/**
 * 個人側からの命令を受けて実行し、結果を返す（画面は出さない）。箱側でだけ有効。
 * 取り決めは [BoxProtocol]。毎回送り元を検証し、自分自身（個人側インスタンス）以外は断る。
 */
class BoxCommandActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val start = SystemClock.elapsedRealtime()
        val result = handle(intent ?: Intent())
        val data = Intent().apply {
            putExtra(BoxProtocol.R_OK, result.ok)
            putExtra(BoxProtocol.R_MESSAGE, result.message)
            putExtra(BoxProtocol.R_ELAPSED_MS, SystemClock.elapsedRealtime() - start)
            putExtra(BoxProtocol.R_DETAIL_KEYS, result.detail.keys.toTypedArray())
            putExtra(BoxProtocol.R_DETAIL_VALUES, result.detail.values.toTypedArray())
        }
        setResult(RESULT_OK, data)
        finish()
    }

    private fun handle(intent: Intent): BoxResult {
        val callingPkg = callingPackage
        val callingUid = if (Build.VERSION.SDK_INT >= 34) launchedFromUid else CallerCheck.UNKNOWN_UID
        val verdict = CallerCheck.verify(packageName, Process.myUid(), callingPkg, callingUid)
        if (verdict is CallerCheck.Verdict.Denied) {
            AppLog.w("命令を拒否: ${verdict.reason}")
            return BoxResult(false, "命令を拒否しました: ${verdict.reason}")
        }
        val command = Command.parse(intent.getStringExtra(BoxProtocol.EXTRA_COMMAND))
            ?: return BoxResult(false, "不明な命令です: ${intent.getStringExtra(BoxProtocol.EXTRA_COMMAND)}")
        val pkg = intent.getStringExtra(BoxProtocol.EXTRA_PACKAGE)
        val flag = intent.getBooleanExtra(BoxProtocol.EXTRA_FLAG, false)
        AppLog.i("命令を受信: $command ${pkg ?: ""} ${if (pkg != null) flag else ""}")

        val controller = BoxController(this)
        fun needPkg(block: (String) -> BoxResult): BoxResult =
            if (pkg.isNullOrBlank()) BoxResult(false, "パッケージ名が指定されていません") else block(pkg)

        return when (command) {
            Command.PING -> controller.ping(
                mapOf(
                    "送り元パッケージ" to (callingPkg ?: "不明"),
                    "送り元UID" to if (callingUid == CallerCheck.UNKNOWN_UID) "不明（Android 13 以前か未共有）" else callingUid.toString(),
                ),
            )
            Command.INSTALL_EXISTING -> needPkg { controller.installExisting(it) }
            Command.SET_HIDDEN -> needPkg { controller.setHidden(it, flag) }
            Command.SET_SUSPENDED -> needPkg { controller.setSuspended(it, flag) }
            Command.GET_PACKAGE_STATE -> needPkg { controller.packageStateResult(it) }
            Command.GET_BOX_STATE -> controller.boxState()
            Command.ENABLE_SYSTEM_APP -> needPkg { controller.enableSystemApp(it) }
            Command.GET_LOG -> BoxResult(true, AppLog.ring.dump().ifEmpty { "（箱側のログは空です）" })
        }
    }
}
