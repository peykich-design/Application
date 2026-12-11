package com.peykich.himitsu.personal

import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import com.peykich.himitsu.box.BoxController
import com.peykich.himitsu.shared.AppLog
import com.peykich.himitsu.shared.BoxProtocol.Command

/** 診断の1項目。ボタンが複数あるもの（表示・非表示など）は [actions] に並べる。 */
class DiagItem(
    val no: String,
    val title: String,
    val description: String,
    val guide: String? = null,
    val actions: List<DiagAction>,
)

class DiagAction(val label: String, val run: suspend () -> DiagResult)

/**
 * 診断画面（仕様 3.8）の中身。REDMAGIC OS などの仕事用プロファイル実装が使い物になるかを実機で判定する。
 * 個人側インスタンスでだけ使う。
 */
class Diagnostics(private val context: Context, private val client: BoxClient) {
    val results = mutableStateMapOf<String, DiagResult>()
    /** クローン・起動・非表示のテストに使うアプリ */
    val testPackage = mutableStateOf(PersonalProfiles.findCalculator(context) ?: "")

    private val dpm = context.getSystemService(DevicePolicyManager::class.java)

    suspend fun run(item: DiagItem, action: DiagAction) {
        results[item.no] = DiagResult(DiagStatus.RUNNING, action = action.label)
        val start = SystemClock.elapsedRealtime()
        val r = try {
            action.run()
        } catch (e: Exception) {
            AppLog.e("診断 ${item.no} で例外", e)
            DiagResult(DiagStatus.ERROR, BoxController.describe(e))
        }
        val elapsed = r.elapsedMs ?: (SystemClock.elapsedRealtime() - start)
        results[item.no] = r.copy(elapsedMs = elapsed, action = if (item.actions.size > 1) action.label else "")
        AppLog.i("診断 ${item.no}「${item.title}」${action.label}: ${r.status.label} ${r.message.take(200)}")
    }

    private fun BoxReply.toResult(extra: List<Pair<String, String>> = emptyList()) = DiagResult(
        status = if (ok) DiagStatus.SUCCESS else DiagStatus.FAILURE,
        message = message,
        detail = detail + extra + listOfNotNull(boxMs?.let { "箱側の処理時間" to "${it}ms" }),
        elapsedMs = roundTripMs,
    )

    private fun needBox(): DiagResult? =
        if (PersonalProfiles.boxUser(context) == null) DiagResult(DiagStatus.FAILURE, "箱が見つかりません。先に 2 で箱を作ってください") else null

    private fun needPkg(): String? = testPackage.value.trim().ifEmpty { null }

    private val noPkg = DiagResult(DiagStatus.FAILURE, "テストに使うアプリを選んでください")

    val items: List<DiagItem> = listOf(
        DiagItem(
            "1", "箱を作れるか（isProvisioningAllowed）",
            "この端末で仕事用プロファイルを作れるかを OS に問い合わせます。",
            actions = listOf(DiagAction("実行") {
                val allowed = dpm.isProvisioningAllowed(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE)
                val others = PersonalProfiles.otherProfiles(context)
                val detail = listOf(
                    "戻り値" to allowed.toString(),
                    "既にある別プロファイル" to others.size.toString(),
                )
                when {
                    allowed -> DiagResult(DiagStatus.SUCCESS, "作れます", detail)
                    others.isNotEmpty() -> DiagResult(
                        DiagStatus.FAILURE,
                        "作れません。既に仕事用プロファイル（ひみつ箱、会社の管理アプリ、Shelter など）があります",
                        detail,
                    )
                    else -> DiagResult(DiagStatus.FAILURE, "作れません（端末かメーカーの制限の可能性）", detail)
                }
            }),
        ),
        DiagItem(
            "2", "箱を作成できるか",
            "OS の作成画面を開きます。案内に従って進めてください。",
            guide = "作成後、OS のランチャーに「仕事」タブができ、そこに「ひみつ箱」が入っていれば成功です。",
            actions = listOf(DiagAction("作成画面を開く") {
                if (PersonalProfiles.boxUser(context) != null) {
                    return@DiagAction DiagResult(DiagStatus.SUCCESS, "既に箱があります")
                }
                val start = SystemClock.elapsedRealtime()
                val code = client.provision()
                val elapsed = SystemClock.elapsedRealtime() - start
                val box = PersonalProfiles.boxUser(context)
                val detail = listOf("resultCode" to code.toString(), "箱のユーザー" to (box?.toString() ?: "見つからない"))
                when {
                    box != null -> DiagResult(DiagStatus.SUCCESS, "箱ができました", detail, elapsed)
                    code == android.app.Activity.RESULT_OK -> DiagResult(
                        DiagStatus.FAILURE,
                        "作成画面は成功で閉じましたが、まだ箱が見えません。少し待って 3 を実行してください",
                        detail, elapsed,
                    )
                    else -> DiagResult(DiagStatus.FAILURE, "作成が取り消されたか、失敗しました", detail, elapsed)
                }
            }),
        ),
        DiagItem(
            "3", "箱が見えるか（CrossProfileApps.getTargetUserProfiles）",
            "このアプリが入っている別プロファイル＝箱を探します。",
            guide = "見つからないときは「箱側を開く」で箱の中のひみつ箱を起動すると、箱側の初期化がやり直されます。",
            actions = listOf(
                DiagAction("実行") {
                    val box = PersonalProfiles.boxUser(context)
                    val detail = listOf(
                        "getTargetUserProfiles" to (box?.toString() ?: "空"),
                        "UserManager の別プロファイル" to PersonalProfiles.otherProfiles(context).joinToString().ifEmpty { "なし" },
                        "命令の経路" to client.resolveRoute().joinToString().ifEmpty { "なし" },
                    )
                    if (box != null) DiagResult(DiagStatus.SUCCESS, "箱が見えます", detail)
                    else DiagResult(DiagStatus.FAILURE, "箱が見えません", detail)
                },
                DiagAction("箱側を開く") {
                    val box = PersonalProfiles.boxUser(context)
                        ?: return@DiagAction DiagResult(DiagStatus.FAILURE, "箱が見えないので開けません")
                    PersonalProfiles.openBoxSide(context, box)
                    DiagResult(DiagStatus.CHECK, "箱側の画面を開きました。「初期化：成功」と出ていれば、戻って 4 を実行してください")
                },
            ),
        ),
        DiagItem(
            "4", "箱へ命令が届くか（往復）",
            "個人側から箱側へ疎通確認の命令を送り、返事を受け取ります。",
            guide = "一瞬「仕事用プロファイルに切り替え」のような表示が出ることがあります。",
            actions = listOf(DiagAction("実行") {
                needBox() ?: client.send(Command.PING).toResult(listOf("命令の経路" to client.resolveRoute().joinToString().ifEmpty { "なし" }))
            }),
        ),
        DiagItem(
            "5", "アプリを箱にクローンできるか（installExistingPackage）",
            "下で選んだアプリを箱にクローンします。元のアプリは消えません。",
            actions = listOf(DiagAction("実行") {
                val pkg = needPkg() ?: return@DiagAction noPkg
                needBox() ?: client.send(Command.INSTALL_EXISTING, pkg).toResult()
            }),
        ),
        DiagItem(
            "6", "クローンしたアプリを起動できるか（LauncherApps）",
            "個人側から箱の中のアプリの一覧を取り、起動します。",
            guide = "起動したアプリのアイコンやタスク一覧に仕事用のマーク（かばん）が付いていれば、箱の中で動いています。",
            actions = listOf(DiagAction("実行") {
                val pkg = needPkg() ?: return@DiagAction noPkg
                val box = PersonalProfiles.boxUser(context) ?: return@DiagAction needBox()!!
                val list = PersonalProfiles.activities(context, pkg, box)
                val detail = listOf("getActivityList" to list.joinToString { it.componentName.flattenToShortString() }.ifEmpty { "空" })
                val first = list.firstOrNull()
                    ?: return@DiagAction DiagResult(DiagStatus.FAILURE, "箱の中にこのアプリの起動画面が見つかりません（未クローンか非表示）", detail)
                PersonalProfiles.startMain(context, first.componentName, box)
                DiagResult(DiagStatus.SUCCESS, "起動しました（ラベル：${first.label}）", detail)
            }),
        ),
        DiagItem(
            "7", "非表示にできるか（setApplicationHidden(true)）",
            "クローンしたアプリを非表示にし、個人側から見えなくなったかも確かめます。",
            guide = "実行後、ホーム画面のアプリ一覧（ドロワー）と「仕事」タブから、そのアプリが消えているか目で確かめてください。",
            actions = listOf(DiagAction("実行") {
                val pkg = needPkg() ?: return@DiagAction noPkg
                needBox() ?: hideAndCheck(pkg, hidden = true)
            }),
        ),
        DiagItem(
            "8", "元に戻せるか（setApplicationHidden(false)）",
            "非表示を解除し、個人側から再び見えるようになったか確かめます。",
            guide = "実行後、「仕事」タブにアプリが戻っているか目で確かめてください。",
            actions = listOf(DiagAction("実行") {
                val pkg = needPkg() ?: return@DiagAction noPkg
                needBox() ?: hideAndCheck(pkg, hidden = false)
            }),
        ),
        DiagItem(
            "9", "非表示中に通知が来ないか（任意）",
            "非表示中のアプリが動かず、通知も出さないかを確かめます。",
            guide = "① 7 で非表示にする ② そのアプリに通知が来る操作をする（例：メッセージアプリなら自分宛てに送る） " +
                "③ 通知が出なければ成功 ④ 8 で元に戻す。「状態を確認」で、今非表示かを箱に問い合わせます。",
            actions = listOf(DiagAction("状態を確認") {
                val pkg = needPkg() ?: return@DiagAction noPkg
                val r = needBox() ?: client.send(Command.GET_PACKAGE_STATE, pkg).toResult()
                if (r.status == DiagStatus.SUCCESS) r.copy(status = DiagStatus.CHECK) else r
            }),
        ),
        DiagItem(
            "10", "再起動後もロック状態から始まるか",
            "箱側は再起動（BOOT_COMPLETED）のたびに、管理しているアプリをすべて非表示にします。",
            guide = "① 5 でクローンし、8 で表示にしておく ② 端末を再起動する ③ この画面で「確認」を押す " +
                "→「再起動時のロック」に再起動後の時刻が出て、アプリが「非表示」なら成功。",
            actions = listOf(DiagAction("確認") {
                val r = needBox() ?: client.send(Command.GET_BOX_STATE).toResult()
                if (r.status == DiagStatus.SUCCESS) r.copy(status = DiagStatus.CHECK) else r
            }),
        ),
        DiagItem(
            "11", "（追加）一時停止にできるか（setPackagesSuspended）",
            "非表示の代わりに、アイコンを薄く残して起動できなくする方式（設定で選べるようにする予定）。",
            guide = "停止中は「仕事」タブでアイコンが灰色になり、タップすると起動できない旨が出れば成功です。",
            actions = listOf(
                DiagAction("停止") {
                    val pkg = needPkg() ?: return@DiagAction noPkg
                    needBox() ?: client.send(Command.SET_SUSPENDED, pkg, flag = true).toResult()
                },
                DiagAction("解除") {
                    val pkg = needPkg() ?: return@DiagAction noPkg
                    needBox() ?: client.send(Command.SET_SUSPENDED, pkg, flag = false).toResult()
                },
            ),
        ),
        DiagItem(
            "12", "（追加）箱の中の Play ストアを使えるか（enableSystemApp）",
            "クローンできないアプリ（分割APKなど）を箱の中で入れるため、Play ストアを有効にします。",
            guide = "実行後、「仕事」タブに Play ストアが出れば成功です。Google アカウントの追加を求められます。",
            actions = listOf(DiagAction("実行") {
                needBox() ?: client.send(Command.ENABLE_SYSTEM_APP, "com.android.vending").toResult()
            }),
        ),
    )

    /** 非表示を切り替え、個人側の LauncherApps から見えるかどうかでも確かめる。 */
    private suspend fun hideAndCheck(pkg: String, hidden: Boolean): DiagResult {
        val reply = client.send(Command.SET_HIDDEN, pkg, flag = hidden)
        val box = PersonalProfiles.boxUser(context)
        val visible = box?.let { PersonalProfiles.activities(context, pkg, it).isNotEmpty() }
        val seen = when (visible) {
            null -> "箱が見えない"
            true -> "見える"
            false -> "見えない"
        }
        val r = reply.toResult(listOf("個人側の LauncherApps から" to seen))
        if (!reply.ok) return r
        val consistent = visible == !hidden
        return if (consistent) r.copy(status = DiagStatus.CHECK, message = "${reply.message}。ランチャーでも目で確かめてください")
        else r.copy(status = DiagStatus.FAILURE, message = "${reply.message}。ただし個人側からの見え方が「$seen」のままです")
    }

    /** 共有用のテキスト。箱が見えれば箱側のログも取り寄せて付ける。 */
    suspend fun buildReport(): String {
        val header = listOf(
            "機種" to "${Build.MANUFACTURER} ${Build.MODEL}",
            "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            "ビルド" to Build.DISPLAY,
            "アプリ" to runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty(),
            "テスト対象" to testPackage.value,
        )
        val body = DiagReport.format(header, items.map { Triple(it.no, it.title, results[it.no] ?: DiagResult.NotRun) })
        val boxLog = if (PersonalProfiles.boxUser(context) != null) {
            val r = client.send(Command.GET_LOG)
            if (r.ok) r.message else "（取得できません: ${r.message}）"
        } else {
            "（箱が無いため取得しません）"
        }
        return buildString {
            appendLine(body)
            appendLine()
            appendLine("## 個人側のログ")
            appendLine(com.peykich.himitsu.shared.AppLog.ring.dump())
            appendLine()
            appendLine("## 箱側のログ")
            append(boxLog)
        }
    }
}
