package com.peykich.himitsu.box

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.peykich.himitsu.shared.AppLog
import com.peykich.himitsu.shared.Profiles

/** 再起動直後は必ずロック状態から始める。箱側でだけ動く（個人側では何もしない）。 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (!Profiles.isBoxSide(context)) return
        AppLog.i("BOOT_COMPLETED を受信。全アプリを非表示にする")
        val result = BoxController(context).lockAll()
        val store = BoxStore(context)
        store.lastBootLockAt = System.currentTimeMillis()
        store.lastBootLockResult = result.message
    }
}
