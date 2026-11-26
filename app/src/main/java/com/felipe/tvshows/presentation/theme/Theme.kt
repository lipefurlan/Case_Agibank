package com.felipe.tvshows.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Paleta da família Cerchia, igual às variáveis CSS do protótipo (--bg, --line, --ink...).
 * Regras: hierarquia pela tinta (ink, ink2, muted), linhas finas no lugar de sombra,
 * laranja só como identidade (botão principal, foco, progresso).
 */
@Immutable
data class SeriesColors(
    val bg: Color,
    val sheet: Color,
    val line: Color,
    val line2: Color,
    val ink: Color,
    val ink2: Color,
    val muted: Color,
    val hatch: Color,
    val flag: Color,
    val accent: Color,
    val accentSoft: Color,
    val accentLine: Color,
    val onAccent: Color,
    val isDark: Boolean,
)

val LightSeriesColors = SeriesColors(
    bg = Color(0xFFFAF9F7), sheet = Color(0xFFFFFFFF), line = Color(0xFFE9E6E1), line2 = Color(0xFFD3CFC8),
    ink = Color(0xFF14120F), ink2 = Color(0xFF5C5852), muted = Color(0xFF8D8882), hatch = Color(0xFFF3F0EB),
    flag = Color(0xFFA3261F), accent = Color(0xFFD4622A), accentSoft = Color(0xFFFDF1EA),
    accentLine = Color(0xFFF4D2BD), onAccent = Color(0xFFFFFFFF), isDark = false,
)

val DarkSeriesColors = SeriesColors(
    bg = Color(0xFF16140F), sheet = Color(0xFF1F1C17), line = Color(0xFF2F2B25), line2 = Color(0xFF433E36),
    ink = Color(0xFFEFEBE4), ink2 = Color(0xFFB9B2A8), muted = Color(0xFF8B847A), hatch = Color(0xFF26221C),
    flag = Color(0xFFEC7B72), accent = Color(0xFFE7824D), accentSoft = Color(0xFF2D1F16),
    accentLine = Color(0xFF5A3520), onAccent = Color(0xFF16140F), isDark = true,
)

/** CompositionLocal = valor "ambiente" que qualquer Composable da árvore lê sem receber por parâmetro. */
val LocalSeriesColors = staticCompositionLocalOf { LightSeriesColors }

/** Atalho: `Series.colors.ink`, `Series.type.display`... */
object Series {
    val colors: SeriesColors @Composable get() = LocalSeriesColors.current
    val type: SeriesType @Composable get() = LocalSeriesType.current
}

/** Tema do app: segue o modo claro/escuro do sistema. */
@Composable
fun SeriesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkSeriesColors else LightSeriesColors
    // Os poucos componentes do Material 3 que usamos (bottom sheet, campo de texto)
    // recebem as mesmas cores, para não destoar.
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent, background = colors.sheet,
            surface = colors.sheet, onSurface = colors.ink, onSurfaceVariant = colors.ink2,
            outline = colors.line2, outlineVariant = colors.line, surfaceContainerLow = colors.sheet,
            error = colors.flag,
        )
    } else {
        lightColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent, background = colors.sheet,
            surface = colors.sheet, onSurface = colors.ink, onSurfaceVariant = colors.ink2,
            outline = colors.line2, outlineVariant = colors.line, surfaceContainerLow = colors.sheet,
            error = colors.flag,
        )
    }
    CompositionLocalProvider(
        LocalSeriesColors provides colors,
        LocalSeriesType provides seriesType(colors),
    ) {
        MaterialTheme(colorScheme = scheme, content = content)
    }
}
