package com.peykich.himitsu.shared

/**
 * 直近 [capacity] 件だけを残すログ。Android に依存しないので単体テストできる。
 * スレッドをまたいで書かれるので synchronized で守る。
 */
class RingLog(private val capacity: Int = 500, private val clock: () -> Long = System::currentTimeMillis) {
    data class Entry(val timeMillis: Long, val level: Char, val message: String)

    private val buffer = ArrayDeque<Entry>(capacity)

    @Synchronized
    fun add(level: Char, message: String) {
        if (buffer.size >= capacity) buffer.removeFirst()
        buffer.addLast(Entry(clock(), level, message))
    }

    @Synchronized
    fun entries(): List<Entry> = buffer.toList()

    @Synchronized
    fun clear() = buffer.clear()

    /** 書き出し用の文字列。時刻は端末のタイムゾーンで「MM-dd HH:mm:ss.SSS」。 */
    fun dump(format: (Long) -> String = ::formatTime): String =
        entries().joinToString("\n") { "${format(it.timeMillis)} ${it.level} ${it.message}" }

    companion object {
        fun formatTime(millis: Long): String =
            java.text.SimpleDateFormat("MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(java.util.Date(millis))
    }
}
