package com.felipe.tvshows.presentation.detail

import androidx.compose.animation.AnimatedContent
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.felipe.tvshows.R
import com.felipe.tvshows.domain.model.StreamingOption
import com.felipe.tvshows.presentation.components.ArrowOutIcon
import com.felipe.tvshows.presentation.components.HairlineProgress
import com.felipe.tvshows.presentation.components.PillButton
import com.felipe.tvshows.presentation.components.PillStyle
import com.felipe.tvshows.presentation.components.blink
import com.felipe.tvshows.presentation.theme.Series
import java.util.Locale

/**
 * "Assistir no streaming": com 1 opção abre direto; com 2 ou mais abre uma folha para escolher.
 * Sem nenhuma opção o botão nem aparece (e "Mais informações" vira o botão principal).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StreamingButton(options: List<StreamingOption>, onOpen: (StreamingOption) -> Unit) {
    if (options.isEmpty()) return
    var picking by rememberSaveable { mutableStateOf(false) }
    PillButton(
        text = if (options.size == 1) stringResource(R.string.detail_watch_on, options.first().name) else stringResource(R.string.detail_watch),
        onClick = { if (options.size == 1) onOpen(options.first()) else picking = true },
        style = PillStyle.Solid,
        modifier = Modifier.fillMaxWidth(),
    )
    if (picking) {
        val c = Series.colors
        ModalBottomSheet(
            onDismissRequest = { picking = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = c.sheet,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        ) {
            Column(Modifier.padding(horizontal = 18.dp).navigationBarsPadding().padding(bottom = 18.dp)) {
                Text(stringResource(R.string.detail_watch_pick).uppercase(), style = Series.type.label)
                Text(stringResource(R.string.detail_watch_pick_body), style = Series.type.small, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp))
                options.forEach { option ->
                    HorizontalDivider(color = c.line)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(role = Role.Button) { picking = false; onOpen(option) }
                            .padding(vertical = 14.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(option.name, style = Series.type.cardTitle.copy(fontSize = 15.sp))
                            Text(option.url.substringAfter("://").removePrefix("www."), style = Series.type.mono.copy(fontSize = 11.sp, color = c.muted), maxLines = 1)
                        }
                        ArrowOutIcon(c.ink)
                    }
                }
            }
        }
    }
}

/** Cartão com linha fina e raio 16, o "card" da família Cerchia. */
@Composable
private fun HairlineCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val c = Series.colors
    Column(
        modifier
            .fillMaxWidth()
            .border(1.dp, c.line, RoundedCornerShape(16.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) { content() }
}

/** Extra de IA: "Vale a pena assistir?". Só aparece se o app foi compilado com URL de backend. */
@Composable
fun InsightSection(state: InsightUiState, onAsk: () -> Unit) {
    if (state is InsightUiState.Hidden) return
    val c = Series.colors
    HairlineCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(8.dp).background(c.accent, CircleShape))
            Box(Modifier.width(8.dp))
            Text(stringResource(R.string.ai_label).uppercase(), style = Series.type.label.copy(color = c.ink))
        }
        AnimatedContent(
            targetState = state,
            transitionSpec = { fadeIn(tween(400)) togetherWith fadeOut(tween(150)) },
            label = "insight",
        ) { s ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                when (s) {
                    InsightUiState.Idle, InsightUiState.Hidden -> {
                        Text(stringResource(R.string.ai_hint), style = Series.type.body)
                        PillButton(stringResource(R.string.ai_ask), onAsk, style = PillStyle.Outline)
                    }
                    InsightUiState.Loading -> {
                        Text(stringResource(R.string.ai_loading), style = Series.type.body.copy(color = c.muted), modifier = Modifier.alpha(blink(1600)))
                        HairlineProgress(active = true)
                    }
                    is InsightUiState.Ready -> Text(s.text, style = Series.type.body.copy(color = c.ink))
                    is InsightUiState.Error -> {
                        Text(
                            stringResource(if (s.limitReached) R.string.ai_limit else R.string.ai_error),
                            style = Series.type.body.copy(color = c.flag),
                        )
                        if (!s.limitReached) PillButton(stringResource(R.string.state_retry), onAsk, style = PillStyle.Outline)
                    }
                }
            }
        }
    }
}

/** Extra de reviews anônimas: média, a review deste aparelho (editável) e a lista. */
@Composable
fun ReviewsSection(state: ReviewsUiState, onSave: (Int, String?) -> Unit, onRetry: () -> Unit) {
    if (state is ReviewsUiState.Hidden) return
    val c = Series.colors
    HairlineCard {
        Text(stringResource(R.string.reviews_label).uppercase(), style = Series.type.label.copy(color = c.ink))
        when (state) {
            ReviewsUiState.Hidden -> Unit
            ReviewsUiState.Loading -> HairlineProgress(active = true)
            ReviewsUiState.Error -> {
                Text(stringResource(R.string.reviews_error), style = Series.type.body.copy(color = c.flag))
                PillButton(stringResource(R.string.state_retry), onRetry, style = PillStyle.Outline)
            }
            is ReviewsUiState.Ready -> {
                val summary = state.summary
                if (summary.count == 0 || summary.average == null) {
                    Text(stringResource(R.string.reviews_empty), style = Series.type.body)
                } else {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(String.format(Locale.US, "%.1f", summary.average), style = Series.type.display.copy(fontSize = 44.sp, lineHeight = 44.sp))
                        Text(
                            stringResource(R.string.reviews_average, String.format(Locale.US, "%.1f", summary.average), summary.count),
                            style = Series.type.small,
                            modifier = Modifier.padding(start = 8.dp, bottom = 6.dp),
                        )
                    }
                }

                // Formulário: começa com a review que este aparelho já mandou (se houver).
                val mine = summary.mine
                var rating by rememberSaveable(mine?.rating) { mutableIntStateOf(mine?.rating ?: 0) }
                var text by rememberSaveable(mine?.text) { mutableStateOf(mine?.text.orEmpty()) }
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
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                PillButton(
                    text = stringResource(if (mine == null) R.string.reviews_send else R.string.reviews_update),
                    onClick = { onSave(rating, text) },
                    enabled = rating in 1..5 && !state.sending,
                    style = PillStyle.Ink,
                )
                if (state.sending) HairlineProgress(active = true)

                summary.reviews.forEach { review ->
                    HorizontalDivider(color = c.line)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("★".repeat(review.rating) + "☆".repeat(5 - review.rating), style = Series.type.mono.copy(color = c.accent, fontSize = 13.sp))
                            Text(
                                (if (review.mine) stringResource(R.string.reviews_mine_tag) else stringResource(R.string.reviews_anonymous)) +
                                    " · " + review.createdAt.take(10),
                                style = Series.type.small,
                                modifier = Modifier.padding(start = 10.dp),
                            )
                        }
                        review.text?.let { Text(it, style = Series.type.body) }
                    }
                }
            }
        }
    }
}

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
                Text(if (star <= rating) "★" else "☆", style = Series.type.display.copy(fontSize = 26.sp, color = if (star <= rating) c.accent else c.line2))
            }
        }
    }
}

