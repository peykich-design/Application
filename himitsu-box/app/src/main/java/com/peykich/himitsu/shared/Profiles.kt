package com.peykich.himitsu.shared

import android.app.admin.DevicePolicyManager
import android.content.Context

/** 今動いているのが個人側か箱側かを判定する。 */
object Profiles {
    /** このアプリがプロファイルオーナーとして動いている＝箱側インスタンス。 */
    fun isBoxSide(context: Context): Boolean = try {
        context.getSystemService(DevicePolicyManager::class.java).isProfileOwnerApp(context.packageName)
    } catch (e: Exception) {
        false
    }
}
