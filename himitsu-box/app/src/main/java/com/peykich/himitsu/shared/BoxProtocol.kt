package com.peykich.himitsu.shared

/**
 * 個人側 → 箱側の命令の取り決め。
 *
 * 送り方（A案を採用）：箱側が addCrossProfileIntentFilter で [ACTION_BOX_COMMAND] を個人側から受けられるようにし、
 * 個人側は startActivityForResult でこのアクションを投げる。OS の転送役（IntentForwarderActivity）が箱側の
 * BoxCommandActivity に届け、結果（setResult）は転送されて個人側に戻る。
 * 個人側では BoxCommandActivity を無効にしてあるので、このアクションの行き先は箱側だけになる。
 *
 * B案（箱側の Bound Service に接続）を採らなかった理由：
 * - 他ユーザーのサービスに繋ぐ公開 API の bindDeviceAdminServiceAsUser は「呼び出し側も管理者」かつ
 *   「関連付け（affiliated）されたユーザー」でないと使えず、個人側（管理者ではない）からは呼べない。
 * - CrossProfileApps.startActivity / bindService 相当は INTERACT_ACROSS_PROFILES が必要で、
 *   管理者の許可リスト（setCrossProfilePackages）に加えてユーザーの同意画面が要る。
 * A案は公開 API だけで完結し、Android 9 から使えるため、こちらを選んだ。
 */
object BoxProtocol {
    const val ACTION_BOX_COMMAND = "com.peykich.himitsu.action.BOX_COMMAND"

    // 命令の引数
    const val EXTRA_COMMAND = "command"
    const val EXTRA_PACKAGE = "package"
    const val EXTRA_FLAG = "flag"

    // 結果
    const val R_OK = "ok"
    const val R_MESSAGE = "message"
    const val R_ELAPSED_MS = "elapsed_ms"
    /** 命令ごとの詳細（キーと値の文字列）。診断画面にそのまま表示する。 */
    const val R_DETAIL_KEYS = "detail_keys"
    const val R_DETAIL_VALUES = "detail_values"

    enum class Command {
        /** 疎通確認。箱側の状態（ユーザー、管理者か、送り元の情報）を返す。 */
        PING,
        /** 個人側にあるアプリを箱にクローンする（installExistingPackage）。 */
        INSTALL_EXISTING,
        /** 表示・非表示を切り替える（setApplicationHidden）。FLAG=true で非表示。 */
        SET_HIDDEN,
        /** 一時停止を切り替える（setPackagesSuspended）。FLAG=true で停止。 */
        SET_SUSPENDED,
        /** 1つのアプリの状態（入っているか、非表示か、停止か）を返す。 */
        GET_PACKAGE_STATE,
        /** 管理しているアプリ全部の状態と、再起動時のロックの記録を返す。 */
        GET_BOX_STATE,
        /** 箱の中のシステムアプリを有効にする（enableSystemApp。Play ストア用）。 */
        ENABLE_SYSTEM_APP,
        /** 箱側のログを返す。 */
        GET_LOG,
        ;

        companion object {
            fun parse(name: String?): Command? = entries.firstOrNull { it.name == name }
        }
    }
}
