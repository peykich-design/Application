package com.peykich.himitsu.box

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.IntentFilter
import android.content.pm.PackageManager
import com.peykich.himitsu.R
import com.peykich.himitsu.shared.AppLog
import com.peykich.himitsu.shared.BoxProtocol

/**
 * 箱側の初期化。作成完了の通知（アクティビティとブロードキャストの両方が来る）や、
 * 個人側から箱側の画面を開いたときに呼ばれる。何度呼んでもよい作り（冪等）にしている。
 */
object BoxSetup {
    /** 初期化の内容を変えたら上げる。上がっていればプロファイル間のフィルタを登録し直す。 */
    private const val SETUP_VERSION = 1

    @Synchronized
    fun ensure(context: Context, reason: String, force: Boolean = false): BoxResult {
        val dpm = context.getSystemService(DevicePolicyManager::class.java)
        if (!dpm.isProfileOwnerApp(context.packageName)) {
            AppLog.w("初期化をスキップ（箱の管理者ではない）: $reason")
            return BoxResult(false, "この画面は箱の管理者として動いていません")
        }
        val admin = HimitsuAdminReceiver.component(context)
        val store = BoxStore(context)
        val detail = linkedMapOf<String, String>()
        val steps = mutableListOf<String>()

        fun step(name: String, block: () -> Unit) {
            try {
                block()
                detail[name] = "成功"
            } catch (e: Exception) {
                detail[name] = BoxController.describe(e)
                steps += name
                AppLog.e("初期化の「$name」に失敗", e)
            }
        }

        step("名前の設定") { dpm.setProfileName(admin, context.getString(R.string.box_name)) }
        step("命令の受け口を有効化") {
            context.packageManager.setComponentEnabledSetting(
                ComponentName(context, BoxCommandActivity::class.java),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
        if (force || store.setupVersion < SETUP_VERSION) {
            step("プロファイル間フィルタの登録") {
                val filter = IntentFilter(BoxProtocol.ACTION_BOX_COMMAND).apply {
                    addCategory("android.intent.category.DEFAULT")
                }
                dpm.addCrossProfileIntentFilter(admin, filter, DevicePolicyManager.FLAG_PARENT_CAN_ACCESS_MANAGED)
            }
        } else {
            detail["プロファイル間フィルタの登録"] = "登録済み"
        }
        // setProfileEnabled は最後に呼ぶ（これで個人側のランチャーやアプリから箱が見えるようになる）。
        step("箱を有効化") { dpm.setProfileEnabled(admin) }

        val ok = steps.isEmpty()
        if (ok) store.setupVersion = SETUP_VERSION
        AppLog.i("箱側の初期化（$reason）: ${if (ok) "成功" else "一部失敗 $steps"}")
        return BoxResult(ok, if (ok) "初期化しました" else "初期化の一部に失敗しました: ${steps.joinToString()}", detail)
    }
}
