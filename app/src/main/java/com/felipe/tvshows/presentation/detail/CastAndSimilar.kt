package com.felipe.tvshows.presentation.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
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
            .width(72.dp)
            // Para o leitor de tela: um item só, "Fulano, como Personagem".
            .clearAndSetSemantics { contentDescription = description },
    ) {
        var failed by remember(member.imageUrl) { mutableStateOf(false) }
        Box(
            Modifier
                .size(60.dp)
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
                    modifier = Modifier.size(60.dp),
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
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel(stringResource(R.string.detail_similar))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(end = 18.dp)) {
            items(shows, key = { it.id }) { show ->
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .width(92.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(role = Role.Button, onClickLabel = stringResource(R.string.list_open_show, show.name)) { onOpen(show) },
                ) {
                    ShowPoster(imageUrl = show.imageUrl, name = show.name, corner = 12.dp, initialsSize = 20.sp, modifier = Modifier.fillMaxWidth())
                    Text(
                        show.name,
                        style = Series.type.small.copy(color = Series.colors.ink),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.height(34.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text.uppercase(), style = Series.type.label, modifier = Modifier.semantics { heading() })
}

private fun initials(name: String): String =
    name.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.first().uppercase() }
