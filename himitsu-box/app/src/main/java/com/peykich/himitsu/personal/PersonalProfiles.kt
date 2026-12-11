package com.peykich.himitsu.personal

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.CrossProfileApps
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import com.peykich.himitsu.ui.MainActivity

/**
 * 個人側から箱を見るための読み取り系の処理（管理 API は使わない）。
 * - CrossProfileApps（API 28）：このアプリが入っている別プロファイル＝箱を探す
 * - LauncherApps（API 21）：箱の中のアプリのアイコン・ラベル・起動
 */
object PersonalProfiles {
    /** 箱のユーザー。箱が無い・まだ有効になっていない・このアプリが入っていないときは null。 */
    fun boxUser(context: Context): UserHandle? =
        context.getSystemService(CrossProfileApps::class.java).targetUserProfiles.firstOrNull()

    /** 自分以外のプロファイル（他社の仕事用プロファイルを含む）。 */
    fun otherProfiles(context: Context): List<UserHandle> =
        context.getSystemService(UserManager::class.java).userProfiles.filter { it != Process.myUserHandle() }

    /** 個人側でランチャーに出るアプリ（自分を除く）。ラベル順。 */
    fun personalLauncherApps(context: Context): List<LauncherActivityInfo> =
        context.getSystemService(LauncherApps::class.java)
            .getActivityList(null, Process.myUserHandle())
            .filter { it.applicationInfo.packageName != context.packageName }
            .distinctBy { it.applicationInfo.packageName }
            .sortedBy { it.label.toString() }

    fun activities(context: Context, pkg: String, user: UserHandle): List<LauncherActivityInfo> =
        context.getSystemService(LauncherApps::class.java).getActivityList(pkg, user)

    fun startMain(context: Context, component: ComponentName, user: UserHandle) {
        context.getSystemService(LauncherApps::class.java).startMainActivity(component, user, null, null)
    }

    /** 箱側のこのアプリの画面を開く（開くと箱側の初期化が走る）。 */
    fun openBoxSide(context: Context, user: UserHandle) {
        context.getSystemService(CrossProfileApps::class.java)
            .startMainActivity(ComponentName(context, MainActivity::class.java), user)
    }

    /** 電卓アプリを探す（診断のクローン対象の初期値）。 */
    fun findCalculator(context: Context): String? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
        context.packageManager.queryIntentActivities(intent, 0).firstOrNull()?.let { return it.activityInfo.packageName }
        val known = listOf(
            "com.google.android.calculator",
            "com.android.calculator2",
            "com.miui.calculator",
            "com.sec.android.app.popupcalculator",
        )
        return known.firstOrNull { pkg ->
            runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isSuccess
        }
    }
}
