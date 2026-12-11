package com.peykich.himitsu.box

/** 箱側の処理の結果。[detail] は診断画面にそのまま並べる補足情報。 */
data class BoxResult(
    val ok: Boolean,
    val message: String,
    val detail: Map<String, String> = emptyMap(),
)
