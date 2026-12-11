package com.peykich.himitsu.box

import android.content.Context

/**
 * 箱側インスタンスが持つ記録（箱ユーザーのデータ領域に保存されるので、個人側からは見えない）。
 * - 管理しているアプリ（ひみつ箱がクローンしたもの）：ロック時にまとめて非表示にする対象
 * - 再起動時のロックの記録：診断項目10で確認する
 * 表示・非表示の「状態」はここに持たない（必ず isApplicationHidden で実際の状態を読む）。
 */
class BoxStore(context: Context) {
    private val prefs = context.getSharedPreferences("box_state", Context.MODE_PRIVATE)

    var managedPackages: Set<String>
        get() = prefs.getStringSet(KEY_MANAGED, emptySet())!!.toSet()
        set(value) = prefs.edit().putStringSet(KEY_MANAGED, value.toSet()).apply()

    fun addManaged(pkg: String) {
        managedPackages = managedPackages + pkg
    }

    fun removeManaged(pkg: String) {
        managedPackages = managedPackages - pkg
    }

    var setupVersion: Int
        get() = prefs.getInt(KEY_SETUP_VERSION, 0)
        set(value) = prefs.edit().putInt(KEY_SETUP_VERSION, value).apply()

    var lastBootLockAt: Long
        get() = prefs.getLong(KEY_BOOT_LOCK_AT, 0L)
        set(value) = prefs.edit().putLong(KEY_BOOT_LOCK_AT, value).apply()

    var lastBootLockResult: String
        get() = prefs.getString(KEY_BOOT_LOCK_RESULT, "") ?: ""
        set(value) = prefs.edit().putString(KEY_BOOT_LOCK_RESULT, value).apply()

    companion object {
        private const val KEY_MANAGED = "managed_packages"
        private const val KEY_SETUP_VERSION = "setup_version"
        private const val KEY_BOOT_LOCK_AT = "boot_lock_at"
        private const val KEY_BOOT_LOCK_RESULT = "boot_lock_result"
    }
}
