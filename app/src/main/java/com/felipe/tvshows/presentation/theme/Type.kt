package com.felipe.tvshows.presentation.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.felipe.tvshows.R

/*
 * Fontes da família Cerchia, empacotadas em res/font (licença OFL, veja docs/fonts-OFL.txt):
 *   Bricolage Grotesque -> títulos ("display")
 *   Instrument Sans     -> texto de interface
 *   JetBrains Mono      -> números e dados (ano, nota, url)
 * São fontes "variáveis": um arquivo só com todos os pesos. No Android 8+ escolhemos o peso
 * pela variação; no Android 7 o sistema usa o peso padrão do arquivo.
 */
@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, weight: Int) =
    Font(res, FontWeight(weight), variationSettings = FontVariation.Settings(FontVariation.weight(weight)))

val Bricolage = FontFamily(
    variable(R.font.bricolage_grotesque, 500),
    variable(R.font.bricolage_grotesque, 600),
    variable(R.font.bricolage_grotesque, 700),
)
val InstrumentSans = FontFamily(
    variable(R.font.instrument_sans, 400),
    variable(R.font.instrument_sans, 500),
    variable(R.font.instrument_sans, 600),
)
val JetBrainsMono = FontFamily(
    variable(R.font.jetbrains_mono, 400),
    variable(R.font.jetbrains_mono, 500),
)

@Immutable
data class SeriesType(
    val display: TextStyle,   // "Séries", título do detalhe (30sp)
    val title: TextStyle,     // títulos de estado (28sp)
    val cardTitle: TextStyle, // nome no card
    val body: TextStyle,
    val small: TextStyle,
    val label: TextStyle,     // RÓTULOS EM CAIXA ALTA
    val mono: TextStyle,
    val button: TextStyle,
)

internal fun seriesType(colors: SeriesColors) = SeriesType(
    display = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 33.sp, letterSpacing = (-0.02).em, color = colors.ink),
    title = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 32.sp, letterSpacing = (-0.02).em, color = colors.ink),
    cardTitle = TextStyle(fontFamily = InstrumentSans, fontWeight = FontWeight.Medium, fontSize = 13.5.sp, lineHeight = 17.5.sp, color = colors.ink),
    body = TextStyle(fontFamily = InstrumentSans, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp, color = colors.ink2),
    small = TextStyle(fontFamily = InstrumentSans, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 16.sp, color = colors.muted),
    label = TextStyle(fontFamily = InstrumentSans, fontWeight = FontWeight.SemiBold, fontSize = 11.5.sp, lineHeight = 15.sp, letterSpacing = 0.08.em, color = colors.muted),
    mono = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 18.sp, color = colors.ink),
    button = TextStyle(fontFamily = InstrumentSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
)

val LocalSeriesType = staticCompositionLocalOf { seriesType(LightSeriesColors) }
