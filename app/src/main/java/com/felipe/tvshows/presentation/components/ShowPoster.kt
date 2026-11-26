package com.felipe.tvshows.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Size
import com.felipe.tvshows.R
import com.felipe.tvshows.presentation.theme.Series

/** Proporção da imagem `medium` do TVmaze: 210 x 295. */
const val POSTER_RATIO = 210f / 295f

/**
 * Pôster reutilizável (lista, leque, detalhe e o pôster que "voa").
 * - Com imagem: Coil baixa e guarda em cache (memória + disco).
 * - Sem imagem (ou se falhar): iniciais da série + selo "sem imagem" sobre o hachurado.
 *
 * `memoryCacheKey(url)` + tamanho original: a mesma imagem tem a mesma chave na lista e no
 * detalhe, então o detalhe abre com o pôster já em memória, sem piscar.
 */
@Composable
fun ShowPoster(
    imageUrl: String?,
    name: String,
    modifier: Modifier = Modifier,
    corner: Dp = 16.dp,
    initialsSize: TextUnit = 34.sp,
    contentDescription: String? = null,
) {
    val colors = Series.colors
    val shape = RoundedCornerShape(corner)
    var failed by remember(imageUrl) { mutableStateOf(false) }
    Box(
        modifier = modifier
            .aspectRatio(POSTER_RATIO)
            .clip(shape)
            .background(colors.sheet)
            .hatched(colors.hatch)
            .border(1.dp, colors.line, shape),
    ) {
        if (imageUrl == null || failed) {
            Column(Modifier.fillMaxSize().padding(10.dp)) {
                Text(
                    text = initials(name),
                    style = Series.type.display.copy(fontSize = initialsSize, lineHeight = initialsSize),
                )
                Box(Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.list_no_image),
                    style = Series.type.mono.copy(fontSize = 10.sp, color = colors.muted),
                    modifier = Modifier
                        .background(colors.sheet, RoundedCornerShape(999.dp))
                        .padding(horizontal = 7.dp, vertical = 1.dp),
                )
            }
        } else {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(imageUrl)
                    .memoryCacheKey(imageUrl)
                    .size(Size.ORIGINAL)
                    .crossfade(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onError = { failed = true },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/** "Postman Pat: Special Delivery" -> "PP" (o mesmo cálculo do protótipo). */
fun initials(name: String): String =
    name.replace(Regex("[^\\p{L}\\p{N} ]"), "")
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }
