package com.peykich.himitsu.personal

/** 診断の結果。Android に依存しない（書き出しの形式を単体テストする）。 */
enum class DiagStatus(val label: String) {
    NOT_RUN("未実行"),
    RUNNING("実行中"),
    SUCCESS("成功"),
    FAILURE("失敗"),
    ERROR("例外"),
    CHECK("目視で確認"),
}

data class DiagResult(
    val status: DiagStatus,
    val message: String = "",
    val detail: List<Pair<String, String>> = emptyList(),
    val elapsedMs: Long? = null,
    /** どのボタンで実行したか（1項目に複数ボタンがあるとき） */
    val action: String = "",
) {
    companion object {
        val NotRun = DiagResult(DiagStatus.NOT_RUN)
    }
}

object DiagReport {
    /** 共有用のテキスト。項目ごとに「番号 題名: 状態 メッセージ (時間)」と詳細を並べる。 */
    fun format(header: List<Pair<String, String>>, items: List<Triple<String, String, DiagResult>>): String = buildString {
        appendLine("# ひみつ箱 診断結果")
        header.forEach { (k, v) -> appendLine("$k: $v") }
        appendLine()
        for ((no, title, r) in items) {
            val time = r.elapsedMs?.let { " (${it}ms)" } ?: ""
            val action = if (r.action.isNotEmpty()) " [${r.action}]" else ""
            appendLine("$no. $title: ${r.status.label}$action$time")
            if (r.message.isNotEmpty()) appendLine("   ${r.message.replace("\n", "\n   ")}")
            r.detail.forEach { (k, v) -> appendLine("   - $k: $v") }
        }
    }.trimEnd()
}
