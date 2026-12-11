package com.peykich.himitsu.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** 孫の手工房の共通スタイル：濃い青灰（#2E3B43）を基調に、モチーフの色（橙・赤・青緑）を差し色にする。 */
object HimitsuColors {
    val Slate = Color(0xFF2E3B43)
    val Teal = Color(0xFF4DB6AC)
    val Amber = Color(0xFFFFB74D)
    val Coral = Color(0xFFE57373)
    val Success = Color(0xFF2E7D32)
    val SuccessDark = Color(0xFF81C784)
    val Failure = Color(0xFFC62828)
    val FailureDark = Color(0xFFEF9A9A)
    val Check = Color(0xFFB26A00)
    val CheckDark = Color(0xFFFFCC80)
}

private val Light = lightColorScheme(
    primary = HimitsuColors.Slate,
    onPrimary = Color.White,
    secondary = Color(0xFF00796B),
    tertiary = Color(0xFFB26A00),
    background = Color(0xFFF6F7F8),
    surface = Color(0xFFF6F7F8),
    surfaceContainer = Color(0xFFE9EDEF),
)

private val Dark = darkColorScheme(
    primary = HimitsuColors.Teal,
    onPrimary = Color(0xFF00201C),
    secondary = HimitsuColors.Teal,
    tertiary = HimitsuColors.Amber,
    background = Color(0xFF12171A),
    surface = Color(0xFF12171A),
    surfaceContainer = Color(0xFF1E262B),
)

@Composable
fun HimitsuTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
