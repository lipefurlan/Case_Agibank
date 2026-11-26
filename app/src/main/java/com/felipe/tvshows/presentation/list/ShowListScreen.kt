package com.felipe.tvshows.presentation.list

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.felipe.tvshows.R
import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.presentation.components.HairlineProgress
import com.felipe.tvshows.presentation.components.POSTER_RATIO
import com.felipe.tvshows.presentation.components.RevealText
import com.felipe.tvshows.presentation.components.ShowPoster
import com.felipe.tvshows.presentation.components.SkeletonBar
import com.felipe.tvshows.presentation.components.StateMessage
import com.felipe.tvshows.presentation.components.pulse
import com.felipe.tvshows.presentation.components.rise
import com.felipe.tvshows.presentation.theme.Series

/**
 * "Route" = a cola entre ViewModel e tela. Ela coleta os StateFlows e repassa valores simples
 * para o ShowListScreen, que não sabe que ViewModel existe (fica fácil de dar Preview e testar).
 *
 * collectAsStateWithLifecycle: só observa o Flow enquanto a tela está visível (STARTED).
 * Com o app em segundo plano, para de coletar e não gasta bateria.
 */
@Composable
fun ShowListRoute(
    viewModel: ShowListViewModel,
    onOpenShow: (show: Show, posterBounds: Rect?) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val favorites by viewModel.favorites.collectAsStateWithLifecycle()
    ShowListScreen(
        state = state,
        favorites = favorites,
        query = viewModel.query,
        onRetry = viewModel::retry,
        onOpenShow = onOpenShow,
    )
}

@Composable
fun ShowListScreen(
    state: ShowListUiState,
    favorites: List<Show>,
    query: String,
    onRetry: () -> Unit,
    onOpenShow: (Show, Rect?) -> Unit,
) {
    val c = Series.colors
    // A animação de entrada (cards "sendo distribuídos") roda uma vez só.
    // rememberSaveable sobrevive à rotação: girar a tela não repete a animação.
    var introPlayed by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.sheet)) {
        AppBar(
            count = when (state) {
                is ShowListUiState.Success -> pluralStringResource(R.plurals.list_results, state.shows.size, state.shows.size)
                ShowListUiState.Empty -> pluralStringResource(R.plurals.list_results, 0, 0)
                ShowListUiState.Loading -> stringResource(R.string.list_loading)
                is ShowListUiState.Error -> "—"
            },
            query = query,
            loading = state is ShowListUiState.Loading,
            animateTitle = !introPlayed,
        )
        // `when` sobre a sealed interface: o compilador garante que os 4 estados foram tratados.
        when (state) {
            ShowListUiState.Loading -> LoadingGrid()
            is ShowListUiState.Error -> StateMessage(
                tag = stringResource(
                    when (state.kind) {
                        ErrorKind.NETWORK -> R.string.state_error_tag_network
                        ErrorKind.SERVER -> R.string.state_error_tag_server
                        ErrorKind.UNKNOWN -> R.string.state_error_tag_unknown
                    },
                ),
                title = stringResource(R.string.state_error_title),
                body = stringResource(
                    when (state.kind) {
                        ErrorKind.NETWORK -> R.string.state_error_body_network
                        ErrorKind.SERVER -> R.string.state_error_body_server
                        ErrorKind.UNKNOWN -> R.string.state_error_body_unknown
                    },
                ),
                actionText = stringResource(R.string.state_retry),
                onAction = onRetry,
                isError = true,
            )
            ShowListUiState.Empty -> StateMessage(
                tag = stringResource(R.string.state_empty_tag),
                title = stringResource(R.string.state_empty_title, query),
                body = stringResource(R.string.state_empty_body),
                actionText = stringResource(R.string.state_refresh),
                onAction = onRetry,
                isError = false,
            )
            is ShowListUiState.Success -> {
                ShowGrid(
                    shows = state.shows,
                    fanShows = favorites.ifEmpty { state.shows },
                    animate = !introPlayed,
                    onOpenShow = onOpenShow,
                )
                LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(1500)
                    introPlayed = true
                }
            }
        }
    }
}

@Composable
private fun AppBar(count: String, query: String, loading: Boolean, animateTitle: Boolean) {
    val c = Series.colors
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 14.dp)) {
            RevealText(stringResource(R.string.list_title), Series.type.display, animate = animateTitle)
            Row(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.list_query, query), style = Series.type.small, modifier = Modifier.weight(1f))
                Text(count, style = Series.type.mono.copy(fontSize = 12.sp, color = c.muted))
            }
        }
        HairlineProgress(active = loading)
    }
}

/** Grade de 2 colunas. O leque e o rótulo "Todas as séries" entram como itens de largura total. */
@Composable
private fun ShowGrid(
    shows: List<Show>,
    fanShows: List<Show>,
    animate: Boolean,
    onOpenShow: (Show, Rect?) -> Unit,
) {
    // rememberLazyGridState é "saveable": ao voltar do detalhe a rolagem continua onde estava.
    val gridState = rememberLazyGridState()
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "fan", contentType = "fan") {
            PosterFan(shows = fanShows, onOpenShow = onOpenShow)
        }
        item(span = { GridItemSpan(maxLineSpan) }, key = "label", contentType = "label") {
            Text(stringResource(R.string.list_all_shows).uppercase(), style = Series.type.label)
        }
        itemsIndexed(shows, key = { _, show -> show.id }, contentType = { _, _ -> "show" }) { index, show ->
            ShowCard(
                show = show,
                onOpen = onOpenShow,
                // Cada card entra um pouco depois do anterior, girando de leve (como cartas na mesa).
                modifier = Modifier.rise(delayMillis = 260 + index * 55, enabled = animate, distance = 22.dp, rotation = -4f),
            )
        }
        item(span = { GridItemSpan(maxLineSpan) }, key = "navbar") {
            Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
        }
    }
}

@Composable
private fun ShowCard(show: Show, onOpen: (Show, Rect?) -> Unit, modifier: Modifier = Modifier) {
    // Guardamos onde o pôster está na janela para o detalhe "voar" a partir dele.
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val openLabel = stringResource(R.string.list_open_show, show.name)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
            .clickable(role = Role.Button, onClickLabel = openLabel) { onOpen(show, bounds) }
            .semantics(mergeDescendants = true) { },
    ) {
        ShowPoster(
            imageUrl = show.imageUrl,
            name = show.name,
            modifier = Modifier
                .fillMaxWidth()
                .onGloballyPositioned { bounds = it.boundsInWindow() },
        )
        Text(
            show.name,
            style = Series.type.cardTitle,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val sub = listOfNotNull(show.genres.firstOrNull(), show.premieredYear).joinToString(" · ")
        if (sub.isNotEmpty()) {
            Text(sub, style = Series.type.small.copy(fontSize = 11.5.sp), modifier = Modifier.padding(top = 0.dp))
        }
    }
}

/** Esqueleto do carregamento: um pôster no lugar do leque e 6 cards pulsando. */
@Composable
private fun LoadingGrid() {
    val c = Series.colors
    val alpha = pulse()
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(232.dp).padding(top = 22.dp), contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
            Box(
                Modifier.width(132.dp).aspectRatio(POSTER_RATIO).alpha(alpha)
                    .background(c.hatch, RoundedCornerShape(16.dp)),
            )
        }
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            repeat(2) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(2) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                Modifier.fillMaxWidth().aspectRatio(POSTER_RATIO).alpha(alpha)
                                    .background(c.hatch, RoundedCornerShape(16.dp)),
                            )
                            SkeletonBar(0.72f, alpha, c.hatch)
                        }
                    }
                }
            }
        }
    }
}

