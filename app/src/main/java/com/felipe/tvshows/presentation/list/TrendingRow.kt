package com.felipe.tvshows.presentation.list

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.felipe.tvshows.R
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.presentation.components.ShowPoster
import com.felipe.tvshows.presentation.theme.Bricolage
import com.felipe.tvshows.presentation.theme.Series

/**
 * "Top 10 do momento": as séries com episódio hoje, da mais popular para a menos.
 * Cada item é um número grande vazado (só o contorno) com o pôster por cima, deslocado
 * para a direita, como nas listas de "em alta" dos streamings.
 */
@Composable
internal fun TrendingRow(shows: List<Show>, onOpenShow: (Show, Rect?) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.list_trending).uppercase(), style = Series.type.label)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            itemsIndexed(shows, key = { _, show -> show.id }) { index, show ->
                TrendingItem(rank = index + 1, show = show, onOpen = onOpenShow)
            }
        }
    }
}

@Composable
private fun TrendingItem(rank: Int, show: Show, onOpen: (Show, Rect?) -> Unit) {
    val c = Series.colors
    var bounds by remember { mutableStateOf<Rect?>(null) }
    val openLabel = stringResource(R.string.list_open_show, show.name)
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .width(if (rank < 10) 132.dp else 150.dp) // o "10" tem dois dígitos e precisa de mais espaço
            .clickable(role = Role.Button, onClickLabel = openLabel) { onOpen(show, bounds) }
            .semantics(mergeDescendants = true) { },
    ) {
        Box {
            // drawStyle = Stroke desenha só o contorno do número (fica leve, sem "pesar" a tela).
            Text(
                rank.toString(),
                style = Series.type.display.copy(
                    fontFamily = Bricolage,
                    fontWeight = FontWeight.Bold,
                    fontSize = 96.sp,
                    lineHeight = 96.sp,
                    color = c.ink2,
                    drawStyle = Stroke(width = 3f),
                ),
                modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 0.dp),
            )
            ShowPoster(
                imageUrl = show.imageUrl,
                name = show.name,
                corner = 12.dp,
                initialsSize = 22.sp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .width(92.dp)
                    .onGloballyPositioned { bounds = it.boundsInWindow() },
            )
        }
        Text(
            show.name,
            style = Series.type.small.copy(fontSize = 11.5.sp, color = c.ink),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = if (rank < 10) 40.dp else 58.dp),
        )
    }
}
