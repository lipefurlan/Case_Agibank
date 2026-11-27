package com.felipe.tvshows.presentation.list

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.felipe.tvshows.R
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.presentation.components.SeriesEasing
import com.felipe.tvshows.presentation.components.ShowPoster
import com.felipe.tvshows.presentation.theme.Bricolage
import com.felipe.tvshows.presentation.theme.Series
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Tempo que cada série fica no centro antes de avançar sozinha. */
private const val HERO_INTERVAL_MS = 4000

/**
 * Carrossel "hero" do topo da lista, no estilo Cerchia: pouca cor, linhas finas, dados em mono.
 *
 * - Fundo: o pôster atual desfocado (Android 12+) ou bem apagado (antes disso), com um degradê
 *   que some no fundo da tela. Dá cor ao topo sem precisar de nenhuma cor nova no tema.
 * - Pôsteres: o do centro grande; os vizinhos aparecem nas bordas, menores e inclinados em 3D
 *   (`rotationY`), como cartas numa vitrine.
 * - Rodapé: rótulo ("Favoritas"/"Destaques"), contador "01 / 06" em mono, nome em Bricolage
 *   e barrinhas de progresso no estilo "stories" que mostram quanto falta para avançar.
 * - Arrastar para os lados troca de série; tocar no meio abre o detalhe; tocar nas bordas troca.
 *
 * Como antes, `position` é um número contínuo (3.4 = entre a série 3 e a 4). Cada pôster calcula
 * a distância `d` até o centro e daí posição, escala, inclinação e opacidade. Animar só
 * `position` move todos juntos. O arraste muda `position` direto e, ao soltar, encaixa na mais perto.
 */
@Composable
fun HeroCarousel(
    shows: List<Show>,
    label: String,
    onOpenShow: (Show, Rect?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (shows.isEmpty()) return
    val n = shows.size
    val c = Series.colors
    // Chave `n`: se a lista mudar (favoritas chegando depois), o estado recomeça.
    var index by rememberSaveable(n) { mutableIntStateOf(0) }
    val position = remember(n) { Animatable(index.toFloat()) }
    val progress = remember(n) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    // O gesture handler vive mais que uma recomposição; assim ele sempre lê a lista e o callback atuais.
    val latestShows by rememberUpdatedState(shows)
    val latestOnOpen by rememberUpdatedState(onOpenShow)
    val bounds = remember { mutableStateMapOf<Int, Rect>() }
    var dragging by remember { mutableStateOf(false) }

    /** Distância "no círculo" de `p` até `from`, entre -n/2 e n/2. */
    fun wrap(p: Float, from: Int): Float {
        var x = (p - from) % n
        if (x > n / 2f) x -= n
        if (x < -n / 2f) x += n
        return x
    }

    /**
     * Leva o carrossel até `to`. `velocity` (em "séries por segundo") vem do arraste: a mola
     * começa nessa velocidade, então o movimento continua o do dedo em vez de recomeçar do zero.
     */
    fun settle(to: Int, velocity: Float = 0f) {
        // Caminho mais curto no círculo (da última para a primeira anda 1 passo, não n-1).
        var delta = (to - index) % n
        if (delta > n / 2) delta -= n
        if (delta < -n / 2) delta += n
        val from = index
        index = Math.floorMod(to, n)
        scope.launch {
            // Normaliza antes de animar, para nunca "dar a volta" pelo lado comprido.
            position.snapTo(from + wrap(position.value, from))
            position.animateTo(
                from + delta.toFloat(),
                spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
                initialVelocity = velocity,
            )
            position.snapTo(index.toFloat())
        }
    }

    // Avança sozinho; a barrinha do item atual enche no mesmo ritmo.
    // A chave `index` reinicia o timer quando o usuário troca manualmente; arrastando, pausa.
    LaunchedEffect(index, n, dragging) {
        progress.snapTo(0f)
        if (dragging || n < 2) return@LaunchedEffect
        progress.animateTo(1f, tween(HERO_INTERVAL_MS, easing = LinearEasing))
        settle(index + 1)
    }

    val current = shows[index.coerceIn(0, n - 1)]
    val previousLabel = stringResource(R.string.list_previous)
    val nextLabel = stringResource(R.string.list_next)
    val openLabel = stringResource(R.string.list_open_show, current.name)

    Column(modifier.fillMaxWidth().padding(top = 6.dp, bottom = 18.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(318.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(c.sheet)
                .border(1.dp, c.line, RoundedCornerShape(24.dp))
                // Toque: no meio abre a série que está no centro; nas bordas troca para a vizinha.
                // Fica no cartão inteiro (e não em cada pôster) para funcionar mesmo durante a animação.
                .pointerInput(n) {
                    detectTapGestures { offset ->
                        val third = size.width / 3f
                        when {
                            offset.x < third * 0.6f -> settle(index - 1)
                            offset.x > size.width - third * 0.6f -> settle(index + 1)
                            else -> latestShows.getOrNull(index)?.let { latestOnOpen(it, bounds[index]) }
                        }
                    }
                }
                // Arraste: o dedo move o carrossel junto (1:1). Ao soltar, a velocidade do gesto
                // decide quantas séries ele anda: um arraste lento encaixa na mais perto, um
                // "fling" rápido pula várias, como numa lista de verdade.
                .pointerInput(n) {
                    val step = 150.dp.toPx()
                    val tracker = VelocityTracker()
                    var start = 0f
                    var acc = 0f
                    detectHorizontalDragGestures(
                        onDragStart = {
                            tracker.resetTracking()
                            start = position.value
                            acc = 0f
                            dragging = true
                        },
                        onDragEnd = {
                            dragging = false
                            // px/s -> séries/s (arrastar para a esquerda avança, por isso o sinal).
                            val v = -tracker.calculateVelocity().x / step
                            // Projeção: onde o carrossel pararia se deslizasse sozinho (~0,3 s de inércia).
                            val projected = position.value + v * 0.3f
                            val jump = (projected - start).roundToInt().coerceIn(-(n / 2), n / 2)
                            settle(Math.round(start) + jump, velocity = v)
                        },
                        onDragCancel = { dragging = false; settle(index) },
                    ) { change, amount ->
                        change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        acc += amount
                        scope.launch { position.snapTo(start - acc / step) }
                    }
                }
                .clearAndSetSemantics {
                    contentDescription = openLabel
                    onClick { onOpenShow(current, bounds[index]); true }
                    customActions = listOf(
                        CustomAccessibilityAction(previousLabel) { settle(index - 1); true },
                        CustomAccessibilityAction(nextLabel) { settle(index + 1); true },
                    )
                },
        ) {
            Backdrop(current)

            shows.forEachIndexed { k, show ->
                var d = k - position.value
                if (d > n / 2f) d -= n
                if (d < -n / 2f) d += n
                val a = abs(d)
                if (a <= 1.6f) {
                    Box(
                        Modifier
                            .align(Alignment.TopCenter)
                            .padding(top = 22.dp)
                            .width(168.dp)
                            .zIndex(10f - a)
                            .graphicsLayer {
                                cameraDistance = 14f * density
                                translationX = d * 150.dp.toPx()
                                rotationY = -d * 22f
                                val s = 1f - a.coerceAtMost(1f) * 0.2f
                                scaleX = s
                                scaleY = s
                                alpha = if (a <= 1f) 1f - a * 0.45f else (1.6f - a) / 0.6f * 0.55f
                            }
                            .onGloballyPositioned { bounds[k] = it.boundsInWindow() },
                    ) {
                        ShowPoster(show.imageUrl, show.name, Modifier.fillMaxWidth(), corner = 14.dp)
                    }
                }
            }

            // Rótulo e contador por cima do fundo, no canto superior.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Box(Modifier.size(6.dp).background(c.accent, CircleShape))
                Text(
                    label.uppercase(),
                    style = Series.type.label.copy(color = c.ink2, fontSize = 10.5.sp),
                    modifier = Modifier.padding(start = 7.dp).weight(1f),
                )
                Text(
                    String.format(Locale.ROOT, "%02d / %02d", index + 1, n),
                    style = Series.type.mono.copy(fontSize = 11.sp, color = c.ink2),
                )
            }

            Caption(
                show = current,
                modifier = Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
            )
        }

        Segments(
            count = n,
            index = index,
            progress = { progress.value },
            modifier = Modifier.padding(top = 12.dp, start = 4.dp, end = 4.dp),
        )
    }
}

/** Pôster atual ampliado e desfocado atrás de tudo, sumindo para a cor do cartão embaixo. */
@Composable
private fun Backdrop(show: Show) {
    val c = Series.colors
    AnimatedContent(
        targetState = show.imageUrl,
        transitionSpec = { fadeIn(tween(700)) togetherWith fadeOut(tween(700)) },
        label = "heroBackdrop",
        modifier = Modifier.fillMaxSize(),
    ) { url ->
        if (url != null) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(url).memoryCacheKey(url).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { scaleX = 1.25f; scaleY = 1.25f }
                    // blur só existe no Android 12+. Antes disso a imagem fica bem apagada.
                    .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(28.dp) else Modifier)
                    .alpha(if (Build.VERSION.SDK_INT >= 31) if (c.isDark) 0.45f else 0.38f else 0.16f),
            )
        } else {
            Box(Modifier.fillMaxSize())
        }
    }
    // Degradê: transparente em cima, cor do cartão embaixo, para a legenda ficar legível.
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0.35f to c.sheet.copy(alpha = 0f), 0.78f to c.sheet.copy(alpha = 0.92f), 1f to c.sheet)),
    )
}

/** Nome em Bricolage e uma linha de dados em mono: gêneros · ano · nota. */
@Composable
private fun Caption(show: Show, modifier: Modifier = Modifier) {
    val c = Series.colors
    AnimatedContent(
        targetState = show,
        transitionSpec = {
            (fadeIn(tween(450)) + slideInVertically(tween(450, easing = SeriesEasing)) { it / 3 }) togetherWith fadeOut(tween(150))
        },
        label = "heroCaption",
        modifier = modifier.fillMaxWidth(),
    ) { s ->
        Column(Modifier.fillMaxWidth()) {
            Text(
                s.name,
                style = Series.type.display.copy(fontFamily = Bricolage, fontSize = 21.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val meta = listOfNotNull(
                s.genres.takeIf { it.isNotEmpty() }?.take(2)?.joinToString(" / "),
                s.premieredYear,
                s.rating?.let { String.format(Locale.ROOT, "★ %.1f", it) },
            ).joinToString("  ·  ").uppercase()
            if (meta.isNotEmpty()) {
                Text(
                    meta,
                    style = Series.type.mono.copy(fontSize = 10.5.sp, color = c.ink2, letterSpacing = 0.6.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}

/** Barrinhas finas, uma por série: as já vistas cheias, a atual enchendo, as próximas vazias. */
@Composable
private fun Segments(count: Int, index: Int, progress: () -> Float, modifier: Modifier = Modifier) {
    val c = Series.colors
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = modifier.fillMaxWidth().height(2.dp)) {
        repeat(count) { k ->
            val fill = when {
                k < index -> 1f
                k == index -> progress()
                else -> 0f
            }
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(1.dp))
                    .background(c.line),
            ) {
                Box(
                    Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fill)
                        .background(if (k == index) c.accent else c.ink2),
                )
            }
        }
    }
}
