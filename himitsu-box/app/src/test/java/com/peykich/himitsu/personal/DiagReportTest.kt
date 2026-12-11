package com.peykich.himitsu.personal

import org.junit.Assert.assertEquals
import org.junit.Test

class DiagReportTest {
    @Test
    fun formatsHeaderItemsAndDetails() {
        val text = DiagReport.format(
            header = listOf("機種" to "REDMAGIC 11 Pro"),
            items = listOf(
                Triple("1", "作れるか", DiagResult(DiagStatus.SUCCESS, "作れます", listOf("戻り値" to "true"), 3)),
                Triple("2", "作成", DiagResult.NotRun),
                Triple("11", "停止", DiagResult(DiagStatus.FAILURE, "だめ\n二行目", elapsedMs = 120, action = "解除")),
            ),
        )
        val expected = """
            # ひみつ箱 診断結果
            機種: REDMAGIC 11 Pro

            1. 作れるか: 成功 (3ms)
               作れます
               - 戻り値: true
            2. 作成: 未実行
            11. 停止: 失敗 [解除] (120ms)
               だめ
               二行目
        """.trimIndent()
        assertEquals(expected, text)
    }
}
