package com.felipe.tvshows.presentation.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.felipe.tvshows.R
import com.felipe.tvshows.domain.model.CastMember
import com.felipe.tvshows.domain.model.ShowExtras
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.presentation.components.ShowPoster
import com.felipe.tvshows.presentation.theme.Series
import java.util.Locale

/*
 * Blocos extras do detalhe (protótipo v3): elenco com fotos, contagem de episódios e
 * "Parecidas com esta". Cada um some sozinho quando não há dados.
 */

@Composable
fun CastSection(state: ExtrasUiState, modifier: Modifier = Modifier) {
    val extras = (state as? ExtrasUiState.Ready)?.extras ?: return
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel(stringResource(R.string.detail_cast))
        if (extras.cast.isNotEmpty()) {
            // LazyRow = lista horizontal que só desenha o que está na tela (como um *ngFor virtualizado).
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(end = 18.dp),
            ) {
                items(extras.cast, key = { it.name }) { CastFace(it) }
            }
        }
        if (extras.episodeCount > 0) EpisodesRow(extras)
    }
}

@Composable
private fun CastFace(member: CastMember) {
    val c = Series.colors
    val description = member.character?.let { stringResource(R.string.detail_cast_as_a11y, member.name, it) } ?: member.name
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .width(84.dp)
            // Para o leitor de tela: um item só, "Fulano, como Personagem".
            .clearAndSetSemantics { contentDescription = description },
    ) {
        var failed by remember(member.imageUrl) { mutableStateOf(false) }
        Box(
            Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(c.hatch)
                .border(1.dp, c.line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (member.imageUrl != null && !failed) {
                AsyncImage(
                    model = member.imageUrl,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    onError = { failed = true },
                    modifier = Modifier.size(72.dp),
                )
            } else {
                Text(initials(member.name), style = Series.type.mono.copy(color = c.ink2, fontSize = 14.sp))
            }
        }
        Text(
            member.name,
            style = Series.type.small.copy(color = c.ink),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        member.character?.let {
            Text(
                stringResource(R.string.detail_cast_as, it),
                style = Series.type.small.copy(color = c.muted, fontSize = 11.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** "N episódios · M temporadas" numa faixa fina, como a de Estreia/Idioma/Nota. */
@Composable
private fun EpisodesRow(extras: ShowExtras) {
    val c = Series.colors
    val episodes = pluralStringResource(R.plurals.detail_episodes, extras.episodeCount, extras.episodeCount)
    val seasons = pluralStringResource(R.plurals.detail_seasons, extras.seasonCount, extras.seasonCount)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, c.line, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(stringResource(R.string.detail_episodes_label).uppercase(), style = Series.type.label, modifier = Modifier.weight(1f))
        Text(if (extras.seasonCount > 0) "$episodes · $seasons" else episodes, style = Series.type.mono)
    }
}

@Composable
fun SimilarSection(shows: List<Show>, onOpen: (Show) -> Unit, modifier: Modifier = Modifier) {
    if (shows.isEmpty()) return
    // Duas séries por "página": cards maiores e um gesto por par, já que são no máximo 6.
    val pages = remember(shows) { shows.chunked(SIMILAR_PER_PAGE) }
    val pagerState = rememberPagerState { pages.size }
    Column(modifier.padding(end = 18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Box(Modifier.weight(1f)) { SectionLabel(stringResource(R.string.detail_similar)) }
            if (pages.size > 1) {
                Text(
                    String.format(Locale.ROOT, "%02d / %02d", pagerState.currentPage + 1, pages.size),
                    style = Series.type.mono.copy(fontSize = 11.sp, color = Series.colors.muted),
                )
            }
        }
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            verticalAlignment = Alignment.Top,
            key = { pages[it].first().id },
        ) { page ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                pages[page].forEach { show -> SimilarCard(show, onOpen, Modifier.weight(1f)) }
                // Página com uma série só: o espaço vazio mantém o card do mesmo tamanho.
                repeat(SIMILAR_PER_PAGE - pages[page].size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (pages.size > 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth().height(2.dp)) {
                repeat(pages.size) { k ->
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(1.dp))
                            .background(if (k == pagerState.currentPage) Series.colors.accent else Series.colors.line),
                    )
                }
            }
        }
    }
}

@Composable
private fun SimilarCard(show: Show, onOpen: (Show) -> Unit, modifier: Modifier = Modifier) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        // Sem clip no card inteiro: ele cortava a primeira letra da última linha no canto arredondado.
        modifier = modifier
            .clickable(role = Role.Button, onClickLabel = stringResource(R.string.list_open_show, show.name)) { onOpen(show) },
    ) {
        ShowPoster(imageUrl = show.imageUrl, name = show.name, corner = 14.dp, initialsSize = 28.sp, modifier = Modifier.fillMaxWidth())
        Text(
            show.name,
            style = Series.type.cardTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        val meta = listOfNotNull(
            show.genres.firstOrNull(),
            show.premieredYear,
            show.rating?.let { String.format(Locale.ROOT, "★ %.1f", it) },
        ).joinToString(" · ")
        if (meta.isNotEmpty()) {
            Text(meta, style = Series.type.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private const val SIMILAR_PER_PAGE = 2

@Composable
private fun SectionLabel(text: String) {
    Text(text.uppercase(), style = Series.type.label, modifier = Modifier.semantics { heading() })
}

private fun initials(name: String): String =
    name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
