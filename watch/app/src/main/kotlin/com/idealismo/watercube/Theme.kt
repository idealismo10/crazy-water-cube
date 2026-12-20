package com.idealismo.watercube

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.wear.compose.material3.ColorScheme
import androidx.wear.compose.material3.MaterialTheme
import androidx.wear.compose.material3.MotionScheme
import androidx.wear.compose.material3.Shapes
import androidx.wear.compose.material3.Typography

enum class ThemeMode(val storageValue: String, val label: String) {
    AUTO("auto", "跟随系统"),
    LIGHT("light", "浅色"),
    DARK("dark", "深色");

    fun next(): ThemeMode = when (this) {
        AUTO -> LIGHT
        LIGHT -> DARK
        DARK -> AUTO
    }

    companion object {
        fun of(raw: String?): ThemeMode = entries.firstOrNull { it.storageValue == raw } ?: AUTO
    }
}

/** 水主题浅色：清晨水面 */
val WaterLightColors = ColorScheme(
    primary = Color(0xFF0C8CE9),
    primaryDim = Color(0xFF0A6FB8),
    primaryContainer = Color(0xFFBDE4FF),
    onPrimary = Color(0xFFFFFFFF),
    onPrimaryContainer = Color(0xFF042236),
    secondary = Color(0xFF1B91A8),
    secondaryDim = Color(0xFF147283),
    secondaryContainer = Color(0xFFC5EFF5),
    onSecondary = Color(0xFFFFFFFF),
    onSecondaryContainer = Color(0xFF042A31),
    tertiary = Color(0xFFB38B3F),
    tertiaryDim = Color(0xFF8B6A2A),
    tertiaryContainer = Color(0xFFF6E3BE),
    onTertiary = Color(0xFFFFFFFF),
    onTertiaryContainer = Color(0xFF2E2004),
    surfaceContainerLow = Color(0xFFF4FAFD),
    surfaceContainer = Color(0xFFEAF4FA),
    surfaceContainerHigh = Color(0xFFD9ECF7),
    onSurface = Color(0xFF0C1A26),
    onSurfaceVariant = Color(0xFF3E5C70),
    outline = Color(0xFF8FA9B9),
    outlineVariant = Color(0xFFC3D6E1),
    background = Color(0xFFEAF4FA),
    onBackground = Color(0xFF0C1A26),
    error = Color(0xFFB3261E),
    errorDim = Color(0xFF8C1D18),
    errorContainer = Color(0xFFF9DEDC),
    onError = Color(0xFFFFFFFF),
    onErrorContainer = Color(0xFF410E0B),
)

/** 水主题深色：深夜水面 */
val WaterDarkColors = ColorScheme(
    primary = Color(0xFF35B6FF),
    primaryDim = Color(0xFF1B7FBF),
    primaryContainer = Color(0xFF0E3550),
    onPrimary = Color(0xFF03202F),
    onPrimaryContainer = Color(0xFFD6F1FF),
    secondary = Color(0xFF7FD8FF),
    secondaryDim = Color(0xFF4AA8D8),
    secondaryContainer = Color(0xFF0D2E42),
    onSecondary = Color(0xFF02202D),
    onSecondaryContainer = Color(0xFFD6F1FF),
    tertiary = Color(0xFFE8C37A),
    tertiaryDim = Color(0xFFB8934D),
    tertiaryContainer = Color(0xFF3A2E18),
    onTertiary = Color(0xFF2A1E06),
    onTertiaryContainer = Color(0xFFFFE7BA),
    surfaceContainerLow = Color(0xFF0A1E2B),
    surfaceContainer = Color(0xFF0D2635),
    surfaceContainerHigh = Color(0xFF123145),
    onSurface = Color(0xFFEAF6FF),
    onSurfaceVariant = Color(0xFFB7D4E5),
    outline = Color(0xFF4A7188),
    outlineVariant = Color(0xFF24485C),
    background = Color(0xFF06121A),
    onBackground = Color(0xFFEAF6FF),
    error = Color(0xFFFF8A8A),
    errorDim = Color(0xFFB35454),
    errorContainer = Color(0xFF4A1E1E),
    onError = Color(0xFF2A0505),
    onErrorContainer = Color(0xFFFFD6D6),
)

/** Material 3 Expressive 的圆角尺度：比旧界面更圆、更柔和，贴合圆屏。 */
val WaterShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

@Composable
fun WaterCubeTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.AUTO -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    // MotionScheme.expressive() 让 M3 组件、列表变形、Tile 动画统一使用 M3 Expressive 的弹簧动效。
    MaterialTheme(
        colorScheme = if (dark) WaterDarkColors else WaterLightColors,
        typography = Typography(),
        shapes = WaterShapes,
        motionScheme = MotionScheme.expressive(),
        content = content,
    )
}

object WaterPalette {
    val Accent = Color(0xFF35B6FF)
    val AccentDeep = Color(0xFF0C8CE9)
    val Gold = Color(0xFFE8C37A)
    val Pink = Color(0xFFFF8FC7)
    val Scrim = Color(0xCC041019)
}
