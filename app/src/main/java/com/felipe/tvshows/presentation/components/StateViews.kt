package com.felipe.tvshows.presentation.components

import androidx.compose.runtime.getValue
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.felipe.tvshows.R
import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.presentation.theme.Series

/**
 * Tela de estado reutilizável (erro e vazio), igual ao bloco `.state` do protótipo:
 * etiqueta com bolinha, título grande que sobe palavra por palavra, texto e botão.
 * `liveRegion` faz o leitor de tela anunciar a mudança de estado.
 */
@Composable
fun StateMessage(
    tag: String,
    title: String,
    body: String,
    actionText: String,
    onAction: () -> Unit,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = Series.colors
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically),
        modifier = modifier
            .fillMaxSize()
            .padding(start = 26.dp, end = 26.dp, top = 28.dp, bottom = 60.dp)
            .semantics { liveRegion = LiveRegionMode.Polite },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val dotAlpha = if (isError) blink(1200) else 1f
            Box(Modifier.size(6.dp).alpha(dotAlpha).background(if (isError) c.flag else c.muted, CircleShape))
            Box(Modifier.width(8.dp))
            Text(tag.uppercase(), style = Series.type.label.copy(color = if (isError) c.flag else c.muted))
        }
        RevealText(title, Series.type.title)
        Text(body, style = Series.type.body)
        PillButton(
            text = actionText,
            onClick = onAction,
            style = if (isError) PillStyle.Solid else PillStyle.Outline,
        )
    }
}

/**
 * Estado de erro usado pela lista e pelo detalhe. Um único `when` escolhe a etiqueta
 * e o texto para cada [ErrorKind], então as duas telas explicam o erro do mesmo jeito.
 */
@Composable
fun ErrorStateMessage(
    kind: ErrorKind,
    title: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val (tag, body) = when (kind) {
        ErrorKind.NETWORK -> R.string.state_error_tag_network to R.string.state_error_body_network
        ErrorKind.RATE_LIMIT -> R.string.state_error_tag_rate_limit to R.string.state_error_body_rate_limit
        ErrorKind.SERVER -> R.string.state_error_tag_server to R.string.state_error_body_server
        ErrorKind.UNKNOWN -> R.string.state_error_tag_unknown to R.string.state_error_body_unknown
    }
    StateMessage(
        tag = stringResource(tag),
        title = title,
        body = stringResource(body),
        actionText = stringResource(R.string.state_retry),
        onAction = onRetry,
        isError = true,
        modifier = modifier,
    )
}

/** Opacidade que pisca 1 → 0.2 → 1 (bolinha de "ao vivo" / erro). */
@Composable
fun blink(periodMillis: Int): Float {
    val transition = rememberInfiniteTransition(label = "blink")
    val value by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(periodMillis / 2), RepeatMode.Reverse),
        label = "blinkAlpha",
    )
    return value
}

/** Opacidade que pulsa 1 → 0.45 (esqueleto de carregamento). */
@Composable
fun pulse(): Float {
    val transition = rememberInfiniteTransition(label = "pulse")
    val value by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "pulseAlpha",
    )
    return value
}

/**
 * Linha de 1dp com um trecho azul correndo da esquerda para a direita (progresso indeterminado).
 * Quando `active = false` fica só a linha fina.
 */
@Composable
fun HairlineProgress(active: Boolean, modifier: Modifier = Modifier) {
    val c = Series.colors
    val x = if (active) {
        val transition = rememberInfiniteTransition(label = "progress")
        val v by transition.animateFloat(
            initialValue = -1f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(tween(1100)),
            label = "progressX",
        )
        v
    } else null
    Box(
        modifier
            .fillMaxWidth()
            .height(if (active) 2.dp else 1.dp)
            .background(c.line)
            .drawBehind {
                if (x != null) {
                    val w = size.width * 0.4f
                    drawRect(c.accent, topLeft = androidx.compose.ui.geometry.Offset(x * w, 0f), size = androidx.compose.ui.geometry.Size(w, size.height))
                }
            },
    )
}

/** Barrinha arredondada do esqueleto. */
@Composable
fun SkeletonBar(widthFraction: Float, alpha: Float, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .fillMaxWidth(widthFraction)
            .height(10.dp)
            .alpha(alpha)
            .background(color, CircleShape),
    )
}
