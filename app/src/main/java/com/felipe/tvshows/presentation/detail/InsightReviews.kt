package com.felipe.tvshows.presentation.detail

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.felipe.tvshows.R
import com.felipe.tvshows.domain.model.Insight
import com.felipe.tvshows.domain.model.Verdict
import com.felipe.tvshows.presentation.components.HairlineProgress
import com.felipe.tvshows.presentation.components.PillButton
import com.felipe.tvshows.presentation.components.PillStyle
import com.felipe.tvshows.presentation.components.pulse
import com.felipe.tvshows.presentation.theme.Series
import kotlinx.coroutines.delay
import java.util.Locale

/*
 * Extras que falam com o backend próprio (protótipo v3):
 *  - "Vale a pena assistir?": botão com borda em gradiente girando, 3 barras de carregamento
 *    e a resposta digitando, com selo de veredito.
 *  - Reviews anônimas: média com estrelas, formulário (5 estrelas + texto) e a lista.
 * Se o app foi compilado sem backendUrl, os dois blocos nem aparecem.
 */

/** Verde do selo "Vale sim". Não faz parte da paleta base, então fica aqui. */
private val Green @Composable get() = if (Series.colors.isDark) Color(0xFF7CC795) else Color(0xFF2F7D4A)

@Composable
fun InsightSection(state: InsightUiState, reviewCount: Int, onAsk: () -> Unit) {
    if (state is InsightUiState.Hidden) return
    AnimatedContent(
        targetState = state,
        transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(150)) },
        contentKey = { it::class }, // anima só quando muda o "tipo" de estado
        label = "insight",
    ) { s ->
        when (s) {
            InsightUiState.Idle, InsightUiState.Hidden -> AskAiButton(onAsk)
            InsightUiState.Loading -> InsightCard { ShimmerBars() }
            is InsightUiState.Ready -> InsightCard {
                InsightResult(s.insight, reviewCount)
            }
            is InsightUiState.Error -> InsightCard {
                Text(
                    stringResource(
                        when (s.reason) {
                            InsightFailure.LIMIT -> R.string.ai_limit
                            InsightFailure.UNAVAILABLE -> R.string.ai_unavailable
                            InsightFailure.OTHER -> R.string.ai_error
                        },
                    ),
                    style = Series.type.body.copy(color = Series.colors.flag),
                )
                if (s.reason != InsightFailure.LIMIT) PillButton(stringResource(R.string.state_retry), onAsk, style = PillStyle.Outline)
            }
        }
    }
}

/** Botão pílula com uma borda em gradiente "cônico" girando devagar (o brilho da IA). */
@Composable
private fun AskAiButton(onAsk: () -> Unit) {
    val c = Series.colors
    val angle by rememberInfiniteTransition(label = "aiBorder").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(4000, easing = LinearEasing)),
        label = "aiBorderAngle",
    )
    val brush = Brush.sweepGradient(listOf(c.accent, c.accentLine, c.sheet, c.accentLine, c.accent))
    val shape = RoundedCornerShape(999.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            // Desenha um círculo grande com o gradiente, girado; o conteúdo por cima deixa
            // aparecer só 1.5dp nas bordas.
            .drawBehind { rotate(angle) { drawCircle(brush, radius = size.maxDimension) } }
            .padding(1.5.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(c.sheet)
                .clickable(role = Role.Button, onClick = onAsk)
                .defaultMinSize(minHeight = 48.dp)
                .padding(horizontal = 22.dp, vertical = 13.dp),
        ) {
            Text("✦", style = Series.type.button.copy(color = c.accent))
            Box(Modifier.width(10.dp))
            Text(stringResource(R.string.ai_ask), style = Series.type.button.copy(color = c.ink))
        }
    }
}

@Composable
private fun InsightCard(content: @Composable () -> Unit) {
    val c = Series.colors
    Column(
        Modifier
            .fillMaxWidth()
            .background(c.accentSoft, RoundedCornerShape(16.dp))
            .border(1.dp, c.accentLine, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(c.accent, CircleShape))
            Box(Modifier.width(8.dp))
            Text(
                stringResource(R.string.ai_result_label).uppercase(),
                style = Series.type.label.copy(color = c.ink),
                modifier = Modifier.semantics { heading() },
            )
        }
        content()
    }
}

/** Três barras pulsando enquanto a IA pensa. */
@Composable
private fun ShimmerBars() {
    val c = Series.colors
    val alpha = pulse()
    val label = stringResource(R.string.ai_loading)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.clearAndSetSemantics { contentDescription = label },
    ) {
        listOf(1f, 0.92f, 0.64f).forEach { width ->
            Box(
                Modifier
                    .fillMaxWidth(width)
                    .height(10.dp)
                    .alpha(alpha)
                    .background(c.accentLine, RoundedCornerShape(999.dp)),
            )
        }
    }
}

@Composable
private fun InsightResult(insight: Insight, reviewCount: Int) {
    val c = Series.colors
    insight.verdict?.let { VerdictPill(it) }
    // Efeito "digitando": revela o texto aos poucos. rememberSaveable lembra que já terminou,
    // então girar a tela mostra o texto inteiro na hora.
    var shown by rememberSaveable(insight.text) { mutableIntStateOf(0) }
    LaunchedEffect(insight.text) {
        while (shown < insight.text.length) {
            shown = (shown + 2).coerceAtMost(insight.text.length)
            delay(14)
        }
    }
    Text(
        insight.text.take(shown),
        style = Series.type.body.copy(color = c.ink),
        // O leitor de tela lê o texto inteiro de uma vez, não letra por letra.
        modifier = Modifier.clearAndSetSemantics { contentDescription = insight.text },
    )
    Text(
        stringResource(R.string.ai_footer, reviewCount),
        style = Series.type.mono.copy(fontSize = 11.sp, color = c.muted),
    )
}

@Composable
private fun VerdictPill(verdict: Verdict) {
    val c = Series.colors
    val (text, color) = when (verdict) {
        Verdict.YES -> stringResource(R.string.ai_verdict_yes) to Green
        Verdict.MAYBE -> stringResource(R.string.ai_verdict_maybe) to c.accent
        Verdict.SKIP -> stringResource(R.string.ai_verdict_skip) to c.flag
    }
    Text(
        text.uppercase(),
        style = Series.type.label.copy(color = color),
        modifier = Modifier
            .border(1.dp, color, RoundedCornerShape(999.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    )
}

/** Reviews anônimas: média, formulário (a review deste aparelho, editável) e a lista. */
@Composable
fun ReviewsSection(state: ReviewsUiState, onSave: (Int, String?) -> Unit, onRetry: () -> Unit) {
    if (state is ReviewsUiState.Hidden) return
    val c = Series.colors
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.reviews_label).uppercase(),
            style = Series.type.label,
            modifier = Modifier.semantics { heading() },
        )
        Column(
            Modifier
                .fillMaxWidth()
                .border(1.dp, c.line, RoundedCornerShape(16.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state) {
                ReviewsUiState.Hidden -> Unit
                ReviewsUiState.Loading -> HairlineProgress(active = true)
                ReviewsUiState.Error -> {
                    Text(stringResource(R.string.reviews_error), style = Series.type.body.copy(color = c.flag))
                    PillButton(stringResource(R.string.state_retry), onRetry, style = PillStyle.Outline)
                }
                is ReviewsUiState.Ready -> ReviewsContent(state, onSave)
            }
        }
    }
}

@Composable
private fun ReviewsContent(state: ReviewsUiState.Ready, onSave: (Int, String?) -> Unit) {
    val c = Series.colors
    val summary = state.summary
    val average = summary.average
    if (summary.count == 0 || average == null) {
        Text(stringResource(R.string.reviews_empty), style = Series.type.body)
    } else {
        val avgText = String.format(Locale.US, "%.1f", average)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.semantics(mergeDescendants = true) {},
        ) {
            Text(avgText, style = Series.type.display.copy(fontSize = 40.sp, lineHeight = 40.sp))
            Column(Modifier.padding(start = 10.dp)) {
                Text(stars(average.toInt()), style = Series.type.mono.copy(color = c.accent, fontSize = 14.sp))
                Text(stringResource(R.string.reviews_average, avgText, summary.count), style = Series.type.small)
            }
        }
    }

    // Formulário: começa com a review que este aparelho já mandou (se houver).
    val mine = summary.mine
    var rating by rememberSaveable(mine?.rating) { mutableIntStateOf(mine?.rating ?: 0) }
    var text by rememberSaveable(mine?.text) { mutableStateOf(mine?.text.orEmpty()) }
    HorizontalDivider(color = c.line)
    Text(stringResource(R.string.reviews_yours).uppercase(), style = Series.type.label)
    StarPicker(rating) { rating = it }
    OutlinedTextField(
        value = text,
        onValueChange = { if (it.length <= 500) text = it },
        placeholder = { Text(stringResource(R.string.reviews_hint), style = Series.type.body.copy(color = c.muted)) },
        textStyle = Series.type.body.copy(color = c.ink),
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = c.accent, unfocusedBorderColor = c.line2, cursorColor = c.accent,
        ),
        minLines = 3,
        modifier = Modifier.fillMaxWidth(),
    )
    PillButton(
        text = stringResource(if (mine == null) R.string.reviews_send else R.string.reviews_update),
        onClick = { onSave(rating, text) },
        enabled = rating in 1..5 && !state.sending,
        style = PillStyle.Ink,
        modifier = Modifier.fillMaxWidth(),
    )
    if (state.sending) HairlineProgress(active = true)
    if (state.sendFailed) Text(stringResource(R.string.reviews_send_error), style = Series.type.small.copy(color = c.flag))
    Text(stringResource(R.string.reviews_anonymous_note), style = Series.type.small.copy(color = c.muted))

    summary.reviews.forEach { review ->
        HorizontalDivider(color = c.line)
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.semantics(mergeDescendants = true) {},
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stars(review.rating),
                    style = Series.type.mono.copy(color = c.accent, fontSize = 13.sp),
                    modifier = Modifier.semantics { contentDescription = "${review.rating}/5" },
                )
                Text(
                    stringResource(if (review.mine) R.string.reviews_mine_tag else R.string.reviews_anonymous) +
                        " · " + review.createdAt.take(10),
                    style = Series.type.small.copy(color = if (review.mine) c.ink else c.ink2),
                    modifier = Modifier.padding(start = 10.dp),
                )
            }
            review.text?.let { Text(it, style = Series.type.body) }
        }
    }
}

private fun stars(rating: Int): String = "★".repeat(rating.coerceIn(0, 5)) + "☆".repeat(5 - rating.coerceIn(0, 5))

/** 5 estrelas tocáveis, cada uma com 48dp de área de toque. */
@Composable
private fun StarPicker(rating: Int, onPick: (Int) -> Unit) {
    val c = Series.colors
    Row {
        (1..5).forEach { star ->
            val label = stringResource(R.string.reviews_star, star)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clickable(role = Role.RadioButton) { onPick(star) }
                    .semantics { contentDescription = label; selected = star == rating },
            ) {
                Text(
                    if (star <= rating) "★" else "☆",
                    style = Series.type.display.copy(fontSize = 26.sp, color = if (star <= rating) c.accent else c.line2),
                )
            }
        }
    }
}
