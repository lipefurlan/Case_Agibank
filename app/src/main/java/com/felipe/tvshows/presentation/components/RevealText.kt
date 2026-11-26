package com.felipe.tvshows.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp

/**
 * Título que aparece palavra por palavra, cada uma subindo de dentro de uma "máscara"
 * (o efeito `wordup` do protótipo). Para o leitor de tela é um texto só (heading).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RevealText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    baseDelayMillis: Int = 0,
    animate: Boolean = true,
) {
    val words = remember(text) { text.split(" ").filter { it.isNotEmpty() } }
    FlowRow(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = text
            heading()
        },
    ) {
        words.forEachIndexed { index, word ->
            val progress = remember(text) { Animatable(if (animate) 0f else 1f) }
            LaunchedEffect(text) {
                if (animate) progress.animateTo(1f, tween(700, delayMillis = baseDelayMillis + index * 70, easing = SeriesEasing))
            }
            Box(Modifier.clipToBounds().padding(bottom = 2.dp)) {
                Text(
                    text = if (index < words.lastIndex) "$word " else word,
                    style = style,
                    modifier = Modifier
                        .graphicsLayer { translationY = (1f - progress.value) * size.height * 1.05f },
                )
            }
        }
    }
}
