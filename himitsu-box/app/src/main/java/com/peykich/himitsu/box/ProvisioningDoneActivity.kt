package com.peykich.himitsu.box

import android.app.Activity
import android.os.Bundle
import com.peykich.himitsu.shared.AppLog

/**
 * 作成完了時に OS が箱側で起動する画面（画面は出さない）。
 * - ACTION_PROVISIONING_SUCCESSFUL：作成完了の通知（ブロードキャストより早く届く）
 * - ACTION_ADMIN_POLICY_COMPLIANCE：Android 10 以降、作成の最後に管理アプリへ「方針への同意」を求める画面。
 *   RESULT_OK を返すと作成が完了する。対応していると PROVISIONING_SUCCESSFUL の代わりにこちらが来る機種がある。
 * どちらでも同じ初期化をして閉じる。
 */
class ProvisioningDoneActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppLog.i("作成完了の画面を受信: ${intent?.action}")
        BoxSetup.ensure(this, reason = intent?.action ?: "unknown")
        setResult(RESULT_OK)
        finish()
    }
}
