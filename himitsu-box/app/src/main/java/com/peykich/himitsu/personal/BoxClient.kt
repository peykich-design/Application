package com.peykich.himitsu.personal

import android.app.ActivityOptions
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.result.ActivityResult
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.contract.ActivityResultContracts
import com.peykich.himitsu.box.HimitsuAdminReceiver
import com.peykich.himitsu.shared.AppLog
import com.peykich.himitsu.shared.BoxProtocol
import com.peykich.himitsu.shared.BoxProtocol.Command
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** 箱側からの返事。[roundTripMs] は送ってから返るまで、[boxMs] は箱側での処理時間。 */
data class BoxReply(
    val ok: Boolean,
    val message: String,
    val detail: List<Pair<String, String>> = emptyList(),
    val roundTripMs: Long = 0,
    val boxMs: Long? = null,
)

/**
 * 個人側から箱側へ命令を送る（取り決めは [BoxProtocol]）。個人側インスタンスでだけ使う。
 * 画面（Activity）の ActivityResultRegistry を使って startActivityForResult し、結果を suspend で待つ。
 * 命令は1つずつ順番に送る（同時に投げると転送の画面が重なるため）。
 */
class BoxClient(private val context: Context, private val registry: ActivityResultRegistry) {
    private val mutex = Mutex()
    private val counter = AtomicInteger()

    /** 箱側の受け口へ届く経路があるか。個人側では OS の転送役（仕事用プロファイルへの転送）が見えるはず。 */
    fun resolveRoute(): List<String> {
        val list = context.packageManager.queryIntentActivities(commandIntent(Command.PING), PackageManager.MATCH_DEFAULT_ONLY)
        return list.map { "${it.activityInfo.packageName}/${it.activityInfo.name}" }
    }

    suspend fun send(command: Command, pkg: String? = null, flag: Boolean = false, timeoutMs: Long = 15_000): BoxReply =
        mutex.withLock {
            val intent = commandIntent(command).apply {
                if (pkg != null) putExtra(BoxProtocol.EXTRA_PACKAGE, pkg)
                putExtra(BoxProtocol.EXTRA_FLAG, flag)
                if (Build.VERSION.SDK_INT >= 34) {
                    // 箱側で getLaunchedFromUid() から送り元の UID を確かめられるよう、身元の共有を許可する
                    val options = ActivityOptions.makeBasic().setShareIdentityEnabled(true).toBundle()
                    putExtra(ActivityResultContracts.StartActivityForResult.EXTRA_ACTIVITY_OPTIONS_BUNDLE, options)
                }
            }
            val start = SystemClock.elapsedRealtime()
            val result = try {
                withTimeoutOrNull(timeoutMs) { startForResult(intent) }
            } catch (e: Exception) {
                AppLog.e("命令 $command を送れません", e)
                return@withLock BoxReply(false, "箱へ命令を送れません（箱が無いか、箱側の初期化が済んでいない可能性）: ${e.message}")
            }
            val elapsed = SystemClock.elapsedRealtime() - start
            if (result == null) {
                AppLog.w("命令 $command の返事が ${timeoutMs}ms 来ない")
                return@withLock BoxReply(false, "箱から ${timeoutMs / 1000} 秒以内に返事がありません", roundTripMs = elapsed)
            }
            parse(command, result, elapsed)
        }

    private fun parse(command: Command, result: ActivityResult, elapsed: Long): BoxReply {
        val data = result.data
        if (result.resultCode != android.app.Activity.RESULT_OK || data == null || !data.hasExtra(BoxProtocol.R_OK)) {
            AppLog.w("命令 $command: 返事が空（resultCode=${result.resultCode}）")
            return BoxReply(
                false,
                "箱から結果が返ってきませんでした（resultCode=${result.resultCode}）。転送の途中で取り消されたか、結果が転送されない端末の可能性",
                roundTripMs = elapsed,
            )
        }
        val keys = data.getStringArrayExtra(BoxProtocol.R_DETAIL_KEYS) ?: emptyArray()
        val values = data.getStringArrayExtra(BoxProtocol.R_DETAIL_VALUES) ?: emptyArray()
        val reply = BoxReply(
            ok = data.getBooleanExtra(BoxProtocol.R_OK, false),
            message = data.getStringExtra(BoxProtocol.R_MESSAGE) ?: "",
            detail = keys.zip(values),
            roundTripMs = elapsed,
            boxMs = data.getLongExtra(BoxProtocol.R_ELAPSED_MS, -1).takeIf { it >= 0 },
        )
        AppLog.i("命令 $command: ${if (reply.ok) "成功" else "失敗"} ${reply.message.take(200)} (${elapsed}ms)")
        return reply
    }

    /** 箱（仕事用プロファイル）の作成画面を開き、閉じたときの resultCode を返す。 */
    suspend fun provision(): Int = mutex.withLock {
        val intent = Intent(DevicePolicyManager.ACTION_PROVISION_MANAGED_PROFILE).apply {
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_DEVICE_ADMIN_COMPONENT_NAME, HimitsuAdminReceiver.component(context))
            putExtra(DevicePolicyManager.EXTRA_PROVISIONING_SKIP_ENCRYPTION, true)
        }
        if (intent.resolveActivity(context.packageManager) == null) {
            throw IllegalStateException("この端末には仕事用プロファイルの作成画面がありません")
        }
        AppLog.i("箱の作成画面を開く")
        val result = startForResult(intent)
        AppLog.i("箱の作成画面が閉じた: resultCode=${result.resultCode}")
        result.resultCode
    }

    private fun commandIntent(command: Command) = Intent(BoxProtocol.ACTION_BOX_COMMAND).apply {
        addCategory(Intent.CATEGORY_DEFAULT)
        putExtra(BoxProtocol.EXTRA_COMMAND, command.name)
    }

    private suspend fun startForResult(intent: Intent): ActivityResult = withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            val key = "box-${counter.incrementAndGet()}"
            lateinit var launcher: ActivityResultLauncher<Intent>
            launcher = registry.register(key, ActivityResultContracts.StartActivityForResult()) { r ->
                launcher.unregister()
                if (cont.isActive) cont.resume(r)
            }
            cont.invokeOnCancellation { launcher.unregister() }
            try {
                launcher.launch(intent)
            } catch (e: Exception) {
                launcher.unregister()
                if (cont.isActive) cont.resumeWithException(e)
            }
        }
    }
}
