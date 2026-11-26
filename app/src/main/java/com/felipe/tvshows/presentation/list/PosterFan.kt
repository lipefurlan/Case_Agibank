package com.felipe.tvshows.presentation.list

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.felipe.tvshows.R
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.presentation.components.ArrowDir
import com.felipe.tvshows.presentation.components.CircleIconButton
import com.felipe.tvshows.presentation.components.SeriesEasing
import com.felipe.tvshows.presentation.components.ShowPoster
import com.felipe.tvshows.presentation.theme.Series
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * O "leque" do topo: pôsteres inclinados em volta do central, girando sozinhos a cada 3,2 s.
 * Tocar no do meio abre o detalhe; tocar num do lado traz ele para o centro.
 *
 * Como funciona: `position` é um número contínuo (ex.: 3.4 = entre a série 3 e a 4).
 * Para cada pôster calculamos a distância `d` até o centro e daí a posição, rotação e escala,
 * exatamente a fórmula do protótipo:
 *   translateX = d * 58dp, translateY = d² * 6dp, rotate = d * 8°, scale = 1 - |d| * 0.09
 * Animar só `position` faz todos os pôsteres se moverem juntos.
 */
@Composable
fun PosterFan(
    shows: List<Show>,
    onOpenShow: (Show, Rect?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (shows.isEmpty()) return
    val n = shows.size
    // Chave `n`: se a lista do leque mudar (favoritas chegando depois), o estado recomeça.
    var index by rememberSaveable(n) { mutableIntStateOf(0) }
    val position = remember(n) { Animatable(index.toFloat()) }
    val scope = rememberCoroutineScope()
    val bounds = remember { mutableStateMapOf<Int, Rect>() }

    fun go(to: Int) {
        // Caminho mais curto no círculo (da última para a primeira anda 1 passo, não n-1).
        var delta = (to - index) % n
        if (delta > n / 2) delta -= n
        if (delta < -n / 2) delta += n
        index = Math.floorMod(to, n)
        scope.launch {
            position.animateTo(position.value + delta, tween(700, easing = SeriesEasing))
            position.snapTo(Math.floorMod(position.value.roundToInt(), n).toFloat())
        }
    }

    // Avança sozinho. A chave `index` reinicia o timer quando o usuário troca manualmente.
    LaunchedEffect(index, n) {
        delay(3200)
        go(index + 1)
    }

    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(232.dp)
                .padding(top = 14.dp),
            contentAlignment = Alignment.TopCenter,
        ) {
            shows.forEachIndexed { k, show ->
                var d = k - position.value
                if (d > n / 2f) d -= n
                if (d < -n / 2f) d += n
                val a = abs(d)
                if (a <= 2.6f) {
                    val isCenter = k == index
                    val label = stringResource(R.string.list_open_show, show.name)
                    Box(
                        Modifier
                            .padding(top = 8.dp)
                            .width(132.dp)
                            .zIndex(10f - a)
                            .graphicsLayer {
                                transformOrigin = TransformOrigin(0.5f, 1.2f)
                                translationX = d * 58.dp.toPx()
                                translationY = a * a * 6.dp.toPx()
                                rotationZ = d * 8f
                                scaleX = 1f - a * 0.09f
                                scaleY = 1f - a * 0.09f
                                alpha = if (a <= 2f) 1f - a * 0.12f else (2.6f - a) / 0.6f * 0.76f
                            }
                            .onGloballyPositioned { bounds[k] = it.boundsInWindow() }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { if (isCenter) onOpenShow(show, bounds[k]) else go(k) }
                            .clearAndSetSemantics {
                                // Só o pôster do centro é anunciado; as setas cuidam da navegação.
                                if (isCenter) {
                                    contentDescription = label
                                    onClick { onOpenShow(show, bounds[k]); true }
                                }
                            },
                    ) {
                        ShowPoster(show.imageUrl, show.name, Modifier.fillMaxWidth())
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 18.dp),
        ) {
            CircleIconButton(ArrowDir.Left, stringResource(R.string.list_previous), onClick = { go(index - 1) })
            AnimatedContent(
                targetState = shows[index.coerceIn(0, n - 1)],
                transitionSpec = {
                    (fadeIn(tween(450)) + slideInVertically(tween(450, easing = SeriesEasing)) { it / 3 }) togetherWith fadeOut(tween(150))
                },
                label = "fanCaption",
                modifier = Modifier.weight(1f),
            ) { show ->
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        show.name,
                        style = Series.type.cardTitle.copy(fontFamily = com.felipe.tvshows.presentation.theme.Bricolage, fontSize = 15.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    val sub = listOfNotNull(show.genres.takeIf { it.isNotEmpty() }?.joinToString(", "), show.premieredYear).joinToString(" · ")
                    Text(sub, style = Series.type.small.copy(fontSize = 11.5.sp), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                }
            }
            CircleIconButton(ArrowDir.Right, stringResource(R.string.list_next), onClick = { go(index + 1) })
        }
        HorizontalDivider(color = Series.colors.line, thickness = 1.dp, modifier = Modifier.padding(bottom = 14.dp))
    }
}
