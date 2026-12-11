package com.peykich.himitsu.shared

import android.util.Log

/**
 * アプリ内のログ。直近500件をメモリに残し、診断画面から書き出せる。
 * 個人側と箱側は別プロセス（別ユーザー）なので、それぞれが自分のログを持つ。
 * 箱側のログは命令 [BoxProtocol.Command.GET_LOG] で個人側へ取り寄せる。
 */
object AppLog {
    private const val TAG = "HimitsuBox"
    val ring = RingLog(500)

    fun i(message: String) {
        Log.i(TAG, message)
        ring.add('I', message)
    }

    fun w(message: String, e: Throwable? = null) {
        val text = if (e != null) "$message: ${e.javaClass.simpleName}: ${e.message}" else message
        Log.w(TAG, text, e)
        ring.add('W', text)
    }

    fun e(message: String, e: Throwable? = null) {
        val text = if (e != null) "$message: ${e.javaClass.simpleName}: ${e.message}" else message
        Log.e(TAG, text, e)
        ring.add('E', text)
    }
}
