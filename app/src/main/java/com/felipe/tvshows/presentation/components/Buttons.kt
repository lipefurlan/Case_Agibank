package com.felipe.tvshows.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.Canvas
import com.felipe.tvshows.presentation.theme.Series

enum class PillStyle { Solid, Ink, Outline }

/**
 * Botão "pílula" do protótipo (raio 999, 48dp de altura = área de toque mínima recomendada).
 * Solid = laranja da marca (ação principal). Outline = ação secundária.
 */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PillStyle = PillStyle.Solid,
    enabled: Boolean = true,
    trailingArrow: Boolean = false,
    leadingPlay: Boolean = false,
) {
    val c = Series.colors
    val (bg, fg, border) = when (style) {
        PillStyle.Solid -> Triple(c.accent, c.onAccent, c.accent)
        PillStyle.Ink -> Triple(c.ink, c.sheet, c.ink)
        PillStyle.Outline -> Triple(c.sheet, c.ink, c.line2)
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(999.dp),
        color = if (enabled) bg else bg.copy(alpha = 0.5f),
        contentColor = fg,
        border = BorderStroke(1.dp, border),
        modifier = modifier.defaultMinSize(minHeight = 48.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
        ) {
            if (leadingPlay) {
                PlayIcon(fg)
                Spacer(Modifier.width(10.dp))
            }
            Text(text, style = Series.type.button, color = fg)
            if (trailingArrow) {
                Spacer(Modifier.width(10.dp))
                ArrowOutIcon(fg)
            }
        }
    }
}

/** Triângulo de "play" do botão Assistir. */
@Composable
fun PlayIcon(color: Color) {
    Canvas(Modifier.size(12.dp)) {
        val path = Path().apply {
            moveTo(size.width * 0.15f, 0f)
            lineTo(size.width, size.height / 2f)
            lineTo(size.width * 0.15f, size.height)
            close()
        }
        drawPath(path, color)
    }
}

/** Ícone ↗ desenhado com linhas finas (o SVG do botão "Mais informações"). */
@Composable
fun ArrowOutIcon(color: Color) {
    Canvas(Modifier.size(14.dp)) {
        val s = size.width / 14f
        val w = 1.4.dp.toPx()
        drawLine(color, Offset(5 * s, 2 * s), Offset(12 * s, 2 * s), w, StrokeCap.Round)
        drawLine(color, Offset(12 * s, 2 * s), Offset(12 * s, 9 * s), w, StrokeCap.Round)
        drawLine(color, Offset(12 * s, 2 * s), Offset(3 * s, 11 * s), w, StrokeCap.Round)
    }
}

enum class ArrowDir { Left, Right, Back }

/**
 * Botão redondo de seta (← → do carrossel e o voltar do detalhe).
 * O círculo visível tem 36-44dp, mas a área de toque é 48dp.
 */
@Composable
fun CircleIconButton(
    dir: ArrowDir,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visibleSize: Int = 36,
) {
    val c = Series.colors
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = c.sheet,
        contentColor = c.ink,
        border = BorderStroke(1.dp, if (dir == ArrowDir.Back) c.line else c.line2),
        modifier = modifier
            .size(maxOf(48, visibleSize).dp)
            .padding(((48 - visibleSize).coerceAtLeast(0) / 2).dp)
            .semantics { contentDescription = label; this.role = Role.Button },
    ) {
        Canvas(Modifier.padding(if (dir == ArrowDir.Back) 12.dp else 10.dp)) {
            val w = 1.5.dp.toPx()
            val cy = size.height / 2
            val ink = c.ink
            when (dir) {
                ArrowDir.Right -> {
                    drawLine(ink, Offset(2f, cy), Offset(size.width - 2f, cy), w, StrokeCap.Round)
                    drawLine(ink, Offset(size.width * 0.6f, cy - size.height * 0.3f), Offset(size.width - 2f, cy), w, StrokeCap.Round)
                    drawLine(ink, Offset(size.width * 0.6f, cy + size.height * 0.3f), Offset(size.width - 2f, cy), w, StrokeCap.Round)
                }
                else -> {
                    drawLine(ink, Offset(size.width - 2f, cy), Offset(2f, cy), w, StrokeCap.Round)
                    drawLine(ink, Offset(size.width * 0.4f, cy - size.height * 0.3f), Offset(2f, cy), w, StrokeCap.Round)
                    drawLine(ink, Offset(size.width * 0.4f, cy + size.height * 0.3f), Offset(2f, cy), w, StrokeCap.Round)
                }
            }
        }
    }
}
