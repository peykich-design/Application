package com.peykich.himitsu.box

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.peykich.himitsu.shared.AppLog

/** 箱のプロファイルオーナーとしての受け口。作成完了の通知（ブロードキャスト）を受けて初期化する。 */
class HimitsuAdminReceiver : DeviceAdminReceiver() {
    override fun onProfileProvisioningComplete(context: Context, intent: Intent) {
        AppLog.i("onProfileProvisioningComplete を受信")
        BoxSetup.ensure(context, reason = "PROFILE_PROVISIONING_COMPLETE")
    }

    override fun onEnabled(context: Context, intent: Intent) {
        AppLog.i("管理者として有効になった")
    }

    companion object {
        fun component(context: Context) = ComponentName(context, HimitsuAdminReceiver::class.java)
    }
}
