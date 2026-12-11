package com.peykich.himitsu.shared

/**
 * 箱側で、命令の送り元が「自分自身（個人側インスタンス）」かを判定する。Android に依存しない。
 *
 * - 送り元のパッケージ名が自分と同じであること（必須）。
 *   同じパッケージ名のアプリは端末に1つしか入らず、ユーザー（プロファイル）が違っても同じ APK・同じ署名なので、
 *   パッケージ名が一致すれば署名も一致する。
 * - 送り元の UID が分かるとき（Android 14 以降の getLaunchedFromUid）は、アプリ ID（UID を 100000 で割った余り）が
 *   自分と同じであること。ユーザーが違うと UID は「ユーザー番号 × 100000 + アプリ ID」で変わるため、余りで比べる。
 */
object CallerCheck {
    const val PER_USER_RANGE = 100_000
    /** Process.INVALID_UID と同じ値。UID が分からないことを表す。 */
    const val UNKNOWN_UID = -1

    sealed class Verdict {
        data object Allowed : Verdict()
        data class Denied(val reason: String) : Verdict()
    }

    fun appId(uid: Int): Int = uid % PER_USER_RANGE

    fun verify(ownPackage: String, ownUid: Int, callingPackage: String?, callingUid: Int): Verdict {
        if (callingPackage == null) {
            return Verdict.Denied("送り元のパッケージが分かりません（startActivityForResult で呼ばれていない）")
        }
        if (callingPackage != ownPackage) {
            return Verdict.Denied("送り元が自分ではありません: $callingPackage")
        }
        if (callingUid != UNKNOWN_UID && appId(callingUid) != appId(ownUid)) {
            return Verdict.Denied("送り元の UID が一致しません: $callingUid")
        }
        return Verdict.Allowed
    }
}
