package com.felipe.tvshows.presentation.list

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.input.ImeAction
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
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.felipe.tvshows.BuildConfig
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
    val searchText by viewModel.query.collectAsStateWithLifecycle()
    val searchedTerm by viewModel.searchedTerm.collectAsStateWithLifecycle()
    val catalog by viewModel.catalog.collectAsStateWithLifecycle()
    ShowListScreen(
        state = state,
        favorites = favorites,
        query = searchedTerm,
        onRetry = viewModel::retry,
        onOpenShow = onOpenShow,
        searchText = searchText,
        onSearchTextChange = viewModel::onQueryChange,
        onSearch = viewModel::searchNow,
        catalog = catalog,
        onLoadMoreCatalog = viewModel::loadMoreCatalog,
    )
}

@Composable
fun ShowListScreen(
    state: ShowListUiState,
    favorites: List<Show>,
    query: String,
    onRetry: () -> Unit,
    onOpenShow: (Show, Rect?) -> Unit,
    searchText: String = "",
    onSearchTextChange: (String) -> Unit = {},
    onSearch: () -> Unit = {},
    catalog: CatalogState = CatalogState(),
    onLoadMoreCatalog: () -> Unit = {},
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
            searchText = searchText,
            onSearchTextChange = onSearchTextChange,
            onSearch = onSearch,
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
                // O carrossel acompanha a busca; as favoritas só entram se a busca render pouco.
                val hero = remember(state.shows, favorites) { selectHeroShows(state.shows, favorites) }
                ShowGrid(
                    shows = state.shows,
                    fanShows = hero.shows,
                    fanLabel = stringResource(if (hero.fromSearch) R.string.list_hero_featured else R.string.list_hero_favorites),
                    query = query,
                    catalog = catalog,
                    onLoadMoreCatalog = onLoadMoreCatalog,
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
private fun AppBar(
    count: String,
    query: String,
    loading: Boolean,
    animateTitle: Boolean,
    searchText: String,
    onSearchTextChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    val c = Series.colors
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Column(Modifier.padding(start = 18.dp, end = 18.dp, top = 10.dp, bottom = 14.dp)) {
            RevealText(stringResource(R.string.list_title), Series.type.display, animate = animateTitle)
            Row(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.list_query, query), style = Series.type.small, modifier = Modifier.weight(1f))
                Text(count, style = Series.type.mono.copy(fontSize = 12.sp, color = c.muted))
            }
            SearchField(
                text = searchText,
                onTextChange = onSearchTextChange,
                onSearch = onSearch,
                modifier = Modifier.padding(top = 12.dp),
            )
        }
        HairlineProgress(active = loading)
    }
}

/**
 * Grade de 2 colunas, de cima para baixo:
 *   carrossel de favoritas -> "Resultados para “postman”" (a busca, até 10) -> "Explorar" (catálogo infinito).
 * Rótulos, carrossel e rodapé entram como itens de largura total.
 */
@Composable
private fun ShowGrid(
    shows: List<Show>,
    fanShows: List<Show>,
    fanLabel: String,
    query: String,
    catalog: CatalogState,
    onLoadMoreCatalog: () -> Unit,
    animate: Boolean,
    onOpenShow: (Show, Rect?) -> Unit,
) {
    // rememberLazyGridState é "saveable": ao voltar do detalhe a rolagem continua onde estava.
    val gridState = rememberLazyGridState()
    // A busca já mostra estas; no "Explorar" ficam só as outras.
    val explore = remember(catalog.shows, shows) {
        val inSearch = shows.mapTo(HashSet()) { it.id }
        catalog.shows.filter { it.id !in inSearch }
    }
    // Rolagem infinita: quando faltam ~8 itens para o fim, pede a próxima página.
    // snapshotFlow transforma o estado do Compose num Flow (como um Observable do RxJS).
    val latestLoadMore by rememberUpdatedState(onLoadMoreCatalog)
    LaunchedEffect(gridState) {
        snapshotFlow {
            val info = gridState.layoutInfo
            (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 8
        }
            .distinctUntilChanged()
            .collect { nearEnd -> if (nearEnd) latestLoadMore() }
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        state = gridState,
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "fan", contentType = "fan") {
            HeroCarousel(shows = fanShows, label = fanLabel, onOpenShow = onOpenShow)
        }
        item(span = { GridItemSpan(maxLineSpan) }, key = "label", contentType = "label") {
            Text(stringResource(R.string.list_results_for, query).uppercase(), style = Series.type.label)
        }
        itemsIndexed(shows, key = { _, show -> show.id }, contentType = { _, _ -> "show" }) { index, show ->
            ShowCard(
                show = show,
                onOpen = onOpenShow,
                // Cada card entra um pouco depois do anterior, girando de leve (como cartas na mesa).
                modifier = Modifier.rise(delayMillis = 260 + index * 55, enabled = animate, distance = 22.dp, rotation = -4f),
            )
        }
        if (explore.isNotEmpty() || catalog.loading) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "explore-label", contentType = "label") {
                Text(
                    stringResource(R.string.list_explore).uppercase(),
                    style = Series.type.label,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }
        // Chave com prefixo: a mesma série pode existir na busca e no catálogo, e a chave precisa ser única.
        items(explore, key = { "c-${it.id}" }, contentType = { "show" }) { show ->
            ShowCard(show = show, onOpen = onOpenShow)
        }
        item(span = { GridItemSpan(maxLineSpan) }, key = "explore-status") {
            ExploreStatus(catalog, onRetry = onLoadMoreCatalog)
        }
        item(span = { GridItemSpan(maxLineSpan) }, key = "navbar") {
            Column(horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                VersionFooter(Modifier.padding(top = 18.dp))
                Spacer(Modifier.windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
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

/** Esqueleto do carregamento: o cartão do carrossel e 4 cards pulsando. */
@Composable
private fun LoadingGrid() {
    val c = Series.colors
    val alpha = pulse()
    Column(Modifier.fillMaxSize()) {
        Box(
            Modifier.padding(start = 18.dp, end = 18.dp, top = 6.dp).fillMaxWidth().height(318.dp)
                .alpha(alpha).background(c.hatch, RoundedCornerShape(24.dp)),
        )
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

/**
 * Campo de busca por nome, no estilo do app: pílula com linha fina, sem sombra.
 * BasicTextField é o campo "cru" do Compose (como um <input> sem estilo); o visual fica todo aqui.
 */
@Composable
private fun SearchField(
    text: String,
    onTextChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Series.colors
    val keyboard = LocalSoftwareKeyboardController.current
    val hint = stringResource(R.string.list_search_hint)
    BasicTextField(
        value = text,
        onValueChange = onTextChange,
        singleLine = true,
        textStyle = Series.type.body.copy(color = c.ink),
        cursorBrush = SolidColor(c.accent),
        // Tecla "Buscar" do teclado: busca na hora e fecha o teclado.
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch(); keyboard?.hide() }),
        modifier = modifier
            .fillMaxWidth()
            .semantics { contentDescription = hint },
        decorationBox = { inner ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .border(1.dp, c.line2, RoundedCornerShape(999.dp))
                    .padding(start = 16.dp, end = 4.dp),
            ) {
                SearchIcon(c.muted)
                Spacer(Modifier.width(10.dp))
                Box(Modifier.weight(1f)) {
                    if (text.isEmpty()) Text(hint, style = Series.type.body.copy(color = c.muted), maxLines = 1)
                    inner()
                }
                if (text.isNotEmpty()) {
                    val clear = stringResource(R.string.list_search_clear)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(role = Role.Button, onClickLabel = clear) { onTextChange("") }
                            .semantics { contentDescription = clear },
                    ) {
                        Text("✕", style = Series.type.small.copy(color = c.ink2))
                    }
                }
            }
        },
    )
}

/** Lupa desenhada com 2 traços (círculo + cabo), como os outros ícones do app. */
@Composable
private fun SearchIcon(color: Color) {
    Canvas(Modifier.size(16.dp)) {
        val w = 1.5.dp.toPx()
        val r = size.width * 0.34f
        val center = Offset(size.width * 0.42f, size.height * 0.42f)
        drawCircle(color, radius = r, center = center, style = Stroke(w))
        drawLine(color, Offset(center.x + r * 0.72f, center.y + r * 0.72f), Offset(size.width * 0.95f, size.height * 0.95f), w, StrokeCap.Round)
    }
}

/**
 * Rodapé discreto com a versão: "v1.0 · a26b9f4 · main".
 * Os valores vêm do BuildConfig, gerado no build a partir do Git (veja app/build.gradle.kts).
 */
@Composable
private fun VersionFooter(modifier: Modifier = Modifier) {
    val text = remember {
        listOf("v${BuildConfig.VERSION_NAME}", BuildConfig.GIT_SHA, BuildConfig.GIT_BRANCH)
            .filter { it.isNotBlank() && it != "HEAD" }
            .distinct()
            .joinToString(" · ")
    }
    Text(
        text,
        style = Series.type.mono.copy(fontSize = 10.5.sp, color = Series.colors.muted),
        modifier = modifier.fillMaxWidth(),
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
    )
}

/** Fim da seção "Explorar": carregando, erro com "tentar de novo" ou fim do catálogo. */
@Composable
private fun ExploreStatus(catalog: CatalogState, onRetry: () -> Unit) {
    val c = Series.colors
    val mono = Series.type.mono.copy(fontSize = 11.sp, color = c.muted)
    Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
        when {
            catalog.loading -> Text(stringResource(R.string.list_loading), style = mono)
            catalog.failed -> Text(
                stringResource(R.string.list_explore_error),
                style = mono.copy(color = c.accent),
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = onRetry)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
            catalog.endReached -> Text(stringResource(R.string.list_explore_end), style = mono)
        }
    }
}
