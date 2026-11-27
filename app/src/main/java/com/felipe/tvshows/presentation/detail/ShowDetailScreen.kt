package com.felipe.tvshows.presentation.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.felipe.tvshows.R
import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.model.StreamingOption
import com.felipe.tvshows.presentation.components.ArrowDir
import com.felipe.tvshows.presentation.components.CircleIconButton
import com.felipe.tvshows.presentation.components.HairlineProgress
import com.felipe.tvshows.presentation.components.PillButton
import com.felipe.tvshows.presentation.components.PillStyle
import com.felipe.tvshows.presentation.components.RevealText
import com.felipe.tvshows.presentation.components.SeriesEasing
import com.felipe.tvshows.presentation.components.ShowPoster
import com.felipe.tvshows.presentation.components.StateMessage
import com.felipe.tvshows.presentation.components.rise
import com.felipe.tvshows.presentation.theme.Series
import com.felipe.tvshows.util.HtmlSummary
import kotlin.math.roundToInt

/** Ações que a tela pede para o Fragment executar (abrir navegador, voltar...). */
data class DetailActions(
    val onBack: () -> Unit,
    val onOpenUrl: (url: String) -> Unit,
    val onOpenShow: (showId: Int) -> Unit,
    val onOpenStreaming: (StreamingOption) -> Unit,
    val isAppInstalled: (url: String) -> Boolean,
)

@Composable
fun ShowDetailRoute(
    viewModel: ShowDetailViewModel,
    startBounds: Rect?,
    actions: DetailActions,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val extras by viewModel.extras.collectAsStateWithLifecycle()
    val similar by viewModel.similar.collectAsStateWithLifecycle()
    val insight by viewModel.insight.collectAsStateWithLifecycle()
    val reviews by viewModel.reviews.collectAsStateWithLifecycle()
    // Idioma atual do app para a IA responder igual: "pt" ou "en".
    val language = LocalConfiguration.current.locales[0].language.let { if (it == "pt") "pt" else "en" }

    when (val s = state) {
        ShowDetailUiState.Loading -> Column(Modifier.fillMaxSize().background(Series.colors.sheet).statusBarsPadding()) {
            HairlineProgress(active = true)
        }
        is ShowDetailUiState.Error -> Box(Modifier.fillMaxSize().background(Series.colors.sheet).statusBarsPadding()) {
            StateMessage(
                tag = stringResource(
                    when (s.kind) {
                        ErrorKind.NETWORK -> R.string.state_error_tag_network
                        ErrorKind.SERVER -> R.string.state_error_tag_server
                        ErrorKind.UNKNOWN -> R.string.state_error_tag_unknown
                    },
                ),
                title = stringResource(R.string.detail_error_title),
                body = stringResource(R.string.state_error_body_network),
                actionText = stringResource(R.string.state_retry),
                onAction = viewModel::retry,
                isError = true,
            )
            CircleIconButton(ArrowDir.Back, stringResource(R.string.detail_back), actions.onBack, Modifier.padding(6.dp), visibleSize = 44)
        }
        is ShowDetailUiState.Success -> ShowDetailScreen(
            show = s.show,
            paragraphs = s.paragraphs,
            startBounds = startBounds,
            actions = actions,
            extras = {
                val reviewCount = (reviews as? ReviewsUiState.Ready)?.summary?.count ?: 0
                InsightSection(insight, reviewCount, onAsk = { viewModel.askInsight(language) })
            },
            belowSummary = {
                CastSection(extras)
                ReviewsSection(reviews, onSave = viewModel::saveReview, onRetry = viewModel::loadReviews)
                SimilarSection(similar, onOpen = { actions.onOpenShow(it.id) })
            },
        )
    }
}

@Composable
fun ShowDetailScreen(
    show: Show,
    paragraphs: List<HtmlSummary.Paragraph>,
    startBounds: Rect?,
    actions: DetailActions,
    extras: @Composable () -> Unit = {},
    belowSummary: @Composable () -> Unit = {},
) {
    val c = Series.colors
    val density = LocalDensity.current

    // ---- Pôster "voando" da lista até o topo do detalhe (shared element) ----
    // Na primeira abertura: medimos onde o pôster de destino ficou (heroBounds) e animamos uma
    // cópia dele saindo de `startBounds` (onde estava na lista). rememberSaveable garante que,
    // ao girar a tela, a animação não roda de novo.
    var flown by rememberSaveable { mutableStateOf(startBounds == null) }
    var heroBounds by remember { mutableStateOf<Rect?>(null) }
    var rootOffset by remember { mutableStateOf(Offset.Zero) }
    val flight = remember { Animatable(0f) }
    val shouldFly = !flown && startBounds != null
    LaunchedEffect(shouldFly, heroBounds) {
        if (shouldFly && heroBounds != null) {
            flight.animateTo(1f, tween(560, easing = SeriesEasing))
            flown = true
        }
    }
    val animateEntrance = shouldFly || !flown

    Box(
        Modifier
            .fillMaxSize()
            .background(c.sheet)
            .onGloballyPositioned { rootOffset = it.positionInWindow() },
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            // ---- Hero: fundo desfocado + pôster sobreposto ----
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .zIndex(1f) // desenha por cima do corpo: o pôster "vaza" 36dp para baixo
                    .background(c.hatch),
            ) {
                if (show.imageUrl != null) {
                    // blur só existe no Android 12+. Antes disso mostramos a imagem bem apagada.
                    AsyncImage(
                        model = show.imageUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer { scaleX = 1.1f; scaleY = 1.1f; clip = true }
                            .then(if (Build.VERSION.SDK_INT >= 31) Modifier.blur(18.dp) else Modifier)
                            .alpha(if (Build.VERSION.SDK_INT >= 31) 0.55f else 0.3f)
                            .rise(0, enabled = animateEntrance, distance = 0.dp),
                    )
                }
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(90.dp)
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, c.sheet))),
                )
                CircleIconButton(
                    ArrowDir.Back,
                    stringResource(R.string.detail_back),
                    actions.onBack,
                    Modifier.statusBarsPadding().padding(6.dp),
                    visibleSize = 44,
                )
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 18.dp)
                        .offset(y = 36.dp)
                        .width(112.dp)
                        .background(c.sheet, RoundedCornerShape(20.dp))
                        .padding(6.dp),
                ) {
                    ShowPoster(
                        imageUrl = show.imageUrl,
                        name = show.name,
                        initialsSize = 30.sp,
                        contentDescription = stringResource(R.string.detail_poster, show.name),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onGloballyPositioned { heroBounds = it.boundsInWindow() }
                            // Escondido enquanto a cópia está voando até aqui.
                            .alpha(if (shouldFly) 0f else 1f),
                    )
                }
            }

            // ---- Corpo ----
            Column(
                verticalArrangement = Arrangement.spacedBy(18.dp),
                modifier = Modifier.padding(start = 18.dp, end = 18.dp, top = 56.dp, bottom = 24.dp),
            ) {
                RevealText(show.name, Series.type.display, baseDelayMillis = 220, animate = animateEntrance)
                Facts(show, Modifier.rise(320, animateEntrance))
                Column(Modifier.rise(400, animateEntrance), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Com opção de streaming, "Assistir" vira o botão principal e "Mais informações" o secundário.
                    StreamingButton(show.streamingOptions, actions.onOpenStreaming, actions.isAppInstalled)
                    PillButton(
                        text = stringResource(R.string.detail_more_info),
                        onClick = { actions.onOpenUrl(show.url) },
                        style = if (show.streamingOptions.isEmpty()) PillStyle.Solid else PillStyle.Outline,
                        trailingArrow = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Column(Modifier.rise(440, animateEntrance), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    extras()
                }
                Summary(paragraphs, Modifier.rise(480, animateEntrance))
                Column(Modifier.rise(520, animateEntrance), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    belowSummary()
                }
                PageLink(show.url, onOpen = { actions.onOpenUrl(show.url) }, modifier = Modifier.rise(560, animateEntrance))
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }

        // ---- A cópia do pôster que voa (desenhada por cima de tudo) ----
        val from = startBounds
        val to = heroBounds
        if (shouldFly && from != null && to != null) {
            val rect = lerp(from, to, flight.value)
            with(density) {
                ShowPoster(
                    imageUrl = show.imageUrl,
                    name = show.name,
                    initialsSize = 30.sp,
                    modifier = Modifier
                        .offset { IntOffset((rect.left - rootOffset.x).roundToInt(), (rect.top - rootOffset.y).roundToInt()) }
                        .size(rect.width.toDp(), rect.height.toDp()),
                )
            }
        }
    }
}

/** A url da série visível e clicável: tocar abre a página, igual ao botão "Mais informações". */
@Composable
private fun PageLink(url: String, onOpen: () -> Unit, modifier: Modifier = Modifier) {
    val c = Series.colors
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(stringResource(R.string.detail_page).uppercase(), style = Series.type.label)
        Text(
            url,
            style = Series.type.mono.copy(fontSize = 12.sp, color = c.ink2, textDecoration = TextDecoration.Underline),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.detail_more_info)) { onOpen() }
                .background(c.hatch, RoundedCornerShape(8.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
        )
    }
}

/** Faixa Estreia | Idioma | Nota, separada por linhas finas. */
@Composable
private fun Facts(show: Show, modifier: Modifier = Modifier) {
    val c = Series.colors
    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .border(1.dp, c.line, RoundedCornerShape(16.dp)),
    ) {
        Fact(stringResource(R.string.detail_premiered), show.premieredYear ?: "—", Modifier.weight(1f))
        Box(Modifier.width(1.dp).fillMaxHeight().background(c.line))
        Fact(stringResource(R.string.detail_language), show.language ?: "—", Modifier.weight(1f))
        Box(Modifier.width(1.dp).fillMaxHeight().background(c.line))
        Fact(stringResource(R.string.detail_rating), show.rating?.toString() ?: "—", Modifier.weight(1f))
    }
}

@Composable
private fun Fact(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label.uppercase(), style = Series.type.label, maxLines = 1)
        Text(value, style = Series.type.mono, maxLines = 1)
    }
}

/** Sinopse: parágrafos vindos do HTML, com negrito e itálico preservados. */
@Composable
private fun Summary(paragraphs: List<HtmlSummary.Paragraph>, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            stringResource(R.string.detail_summary).uppercase(),
            style = Series.type.label,
            modifier = Modifier.semantics { heading() },
        )
        if (paragraphs.isEmpty()) {
            Text(
                stringResource(R.string.detail_no_summary),
                style = Series.type.body.copy(color = Series.colors.muted, fontStyle = FontStyle.Italic),
            )
        } else {
            paragraphs.forEach { Text(it.toAnnotatedString(), style = Series.type.body) }
        }
    }
}

/** Converte o parágrafo do parser em texto estilizado do Compose. */
fun HtmlSummary.Paragraph.toAnnotatedString(): AnnotatedString = buildAnnotatedString {
    spans.forEach { span ->
        withStyle(
            SpanStyle(
                fontWeight = if (span.bold) FontWeight.SemiBold else null,
                fontStyle = if (span.italic) FontStyle.Italic else null,
            ),
        ) { append(span.text) }
    }
}
