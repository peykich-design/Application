package com.peykich.himitsu.box

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.os.SystemClock
import com.peykich.himitsu.shared.AppLog

/**
 * 管理 API（DevicePolicyManager）を呼ぶ処理はすべてここに集める。箱側インスタンスでだけ使う。
 * OS や機種の違いで失敗しうる API が多いので、例外はすべて捕まえて日本語の [BoxResult] にして返す。
 * メーカーごとの回避策が必要になったら、このクラスに書く（M4）。
 *
 * 使っている API と必要な API レベル（すべて minSdk 28 以下で使える）：
 * - installExistingPackage(admin, pkg): Boolean            … API 28
 * - setApplicationHidden / isApplicationHidden             … API 21
 * - setPackagesSuspended(admin, String[], Boolean): String[] … API 24（戻り値は停止できなかったパッケージ）
 * - isPackageSuspended(admin, pkg)                         … API 24（無いと NameNotFoundException）
 * - enableSystemApp(admin, pkg)                            … API 21
 */
class BoxController(private val context: Context) {
    private val dpm = context.getSystemService(DevicePolicyManager::class.java)
    private val admin = HimitsuAdminReceiver.component(context)
    private val store = BoxStore(context)
    private val pm = context.packageManager

    private inline fun call(name: String, block: (MutableMap<String, String>) -> Pair<Boolean, String>): BoxResult {
        val detail = linkedMapOf<String, String>()
        val start = SystemClock.elapsedRealtime()
        return try {
            if (!dpm.isProfileOwnerApp(context.packageName)) {
                return BoxResult(false, "箱の管理者として動いていません（箱が作られていない可能性）")
            }
            val (ok, message) = block(detail)
            AppLog.i("$name: ${if (ok) "成功" else "失敗"} $message (${SystemClock.elapsedRealtime() - start}ms)")
            BoxResult(ok, message, detail)
        } catch (e: Exception) {
            AppLog.e("$name で例外", e)
            BoxResult(false, describe(e), detail)
        }
    }

    fun ping(callerInfo: Map<String, String>): BoxResult = call("PING") { d ->
        d["箱のユーザー"] = Process.myUserHandle().toString()
        d["UID"] = Process.myUid().toString()
        d["プロファイルオーナー"] = dpm.isProfileOwnerApp(context.packageName).toString()
        d["管理しているアプリ"] = store.managedPackages.size.toString()
        d["Android"] = "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
        d.putAll(callerInfo)
        true to "箱側に届きました"
    }

    fun installExisting(pkg: String): BoxResult = call("installExistingPackage($pkg)") { d ->
        if (pkg == context.packageName) return@call false to "ひみつ箱自身はクローンできません"
        val before = packageState(pkg)
        d["実行前"] = before
        val ok = dpm.installExistingPackage(admin, pkg)
        d["戻り値"] = ok.toString()
        d["実行後"] = packageState(pkg)
        if (ok) {
            store.addManaged(pkg)
            true to "箱にクローンしました"
        } else {
            false to "クローンできませんでした（分割APKや、端末の制限の可能性）。箱の中の Play ストアから入れてください"
        }
    }

    fun setHidden(pkg: String, hidden: Boolean): BoxResult = call("setApplicationHidden($pkg, $hidden)") { d ->
        if (pkg == context.packageName) return@call false to "ひみつ箱自身は非表示にできません"
        val ret = dpm.setApplicationHidden(admin, pkg, hidden)
        d["戻り値"] = ret.toString()
        val actual = dpm.isApplicationHidden(admin, pkg)
        d["isApplicationHidden"] = actual.toString()
        // 戻り値ではなく、実際の状態で判定する
        (actual == hidden) to (if (actual == hidden) {
            if (hidden) "非表示にしました" else "表示に戻しました"
        } else {
            "状態が変わりませんでした（戻り値 $ret）"
        })
    }

    fun setSuspended(pkg: String, suspended: Boolean): BoxResult = call("setPackagesSuspended($pkg, $suspended)") { d ->
        if (pkg == context.packageName) return@call false to "ひみつ箱自身は停止できません"
        val failed = dpm.setPackagesSuspended(admin, arrayOf(pkg), suspended)
        d["停止できなかったもの"] = failed.joinToString().ifEmpty { "なし" }
        val actual = dpm.isPackageSuspended(admin, pkg)
        d["isPackageSuspended"] = actual.toString()
        (actual == suspended) to (if (actual == suspended) {
            if (suspended) "一時停止しました" else "一時停止を解除しました"
        } else {
            "状態が変わりませんでした"
        })
    }

    fun packageStateResult(pkg: String): BoxResult = call("状態の取得($pkg)") { d ->
        d["状態"] = packageState(pkg)
        true to packageState(pkg)
    }

    fun boxState(): BoxResult = call("箱の状態の取得") { d ->
        val managed = store.managedPackages.sorted()
        d["管理しているアプリ"] = managed.size.toString()
        managed.forEach { d[it] = packageState(it) }
        val at = store.lastBootLockAt
        d["再起動時のロック"] = if (at == 0L) "記録なし" else
            "${java.text.SimpleDateFormat("MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date(at))} ${store.lastBootLockResult}"
        true to "管理しているアプリ ${managed.size} 件"
    }

    fun enableSystemApp(pkg: String): BoxResult = call("enableSystemApp($pkg)") { d ->
        dpm.enableSystemApp(admin, pkg)
        val state = packageState(pkg)
        d["実行後"] = state
        true to "有効にしました（$state）"
    }

    /** 管理しているアプリをすべて非表示にする。1つ失敗しても残りは続ける。 */
    fun lockAll(): BoxResult = call("全アプリを非表示") { d ->
        var failed = 0
        for (pkg in store.managedPackages) {
            if (pkg == context.packageName) continue
            val ok = try {
                dpm.setApplicationHidden(admin, pkg, true)
                dpm.isApplicationHidden(admin, pkg)
            } catch (e: Exception) {
                AppLog.e("非表示に失敗: $pkg", e)
                false
            }
            d[pkg] = if (ok) "非表示" else "失敗"
            if (!ok) failed++
        }
        (failed == 0) to if (failed == 0) "全${store.managedPackages.size}件を非表示にしました" else "${failed}件を非表示にできませんでした"
    }

    /** 箱の中でのアプリの状態を1行で表す（入っているか・非表示か・停止か）。 */
    private fun packageState(pkg: String): String {
        val info: ApplicationInfo = try {
            pm.getApplicationInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES)
        } catch (e: PackageManager.NameNotFoundException) {
            return "箱に無い"
        }
        val installed = info.flags and ApplicationInfo.FLAG_INSTALLED != 0
        if (!installed) return "箱に未インストール"
        val parts = mutableListOf("インストール済み")
        if (!info.enabled) parts += "無効"
        parts += try {
            if (dpm.isApplicationHidden(admin, pkg)) "非表示" else "表示"
        } catch (e: Exception) {
            "非表示か不明"
        }
        try {
            if (dpm.isPackageSuspended(admin, pkg)) parts += "一時停止中"
        } catch (_: Exception) {
        }
        return parts.joinToString("・")
    }

    companion object {
        /** 例外を、ユーザーにわかる日本語にする。 */
        fun describe(e: Throwable): String = when (e) {
            is SecurityException -> "権限がありません（箱の管理者でないか、この端末で禁止されています）: ${e.message}"
            is PackageManager.NameNotFoundException -> "アプリが見つかりません: ${e.message}"
            is UnsupportedOperationException -> "この端末では使えない機能です: ${e.message}"
            is IllegalArgumentException -> "指定が正しくありません: ${e.message}"
            is IllegalStateException -> "今は実行できない状態です: ${e.message}"
            else -> "予期しないエラー（${e.javaClass.simpleName}）: ${e.message}"
        }
    }
}
