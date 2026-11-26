package com.felipe.tvshows.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** A curva de animação do protótipo: cubic-bezier(.2,.8,.2,1). Rápida no começo, suave no fim. */
val SeriesEasing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

/**
 * Fundo hachurado em diagonal (linhas de 1px a cada 6dp), o "placeholder" de pôster do protótipo:
 * repeating-linear-gradient(135deg, hatch 0 1px, transparent 1px 6px).
 */
fun Modifier.hatched(color: Color, step: Dp = 6.dp): Modifier = drawBehind {
    val gap = step.toPx()
    val stroke = 1.dp.toPx()
    var x = -size.height
    while (x < size.width) {
        drawLine(color, Offset(x, size.height), Offset(x + size.height, 0f), strokeWidth = stroke)
        x += gap
    }
}

/**
 * Entrada "sobe e aparece" (animação `rise` do protótipo). Usada nos blocos do detalhe e nos cards.
 * `enabled = false` desliga (ex.: depois de girar a tela, para não repetir).
 */
@Composable
fun Modifier.rise(delayMillis: Int, enabled: Boolean = true, distance: Dp = 6.dp, rotation: Float = 0f): Modifier {
    if (!enabled) return this
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 700, delayMillis = delayMillis, easing = SeriesEasing))
    }
    return graphicsLayer {
        val p = progress.value
        alpha = p
        translationY = (1f - p) * distance.toPx()
        rotationZ = (1f - p) * rotation
    }
}
