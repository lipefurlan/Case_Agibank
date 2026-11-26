package com.felipe.tvshows.data.mapper

import com.felipe.tvshows.data.remote.dto.ShowDto
import com.felipe.tvshows.domain.model.Show

/**
 * Converte DTO (formato da API) em modelo de domínio (formato do app).
 * É uma "extension function": parece um método de ShowDto, mas é declarada fora da classe.
 */
fun ShowDto.toDomain(): Show = Show(
    id = id,
    name = name,
    // O TVmaze às vezes manda "http://" na imagem; o Android bloqueia http por padrão.
    imageUrl = (image?.medium ?: image?.original)?.toHttps(),
    summaryHtml = summary?.takeIf { it.isNotBlank() },
    url = url ?: "https://www.tvmaze.com/shows/$id",
    genres = genres,
    premieredYear = premiered?.take(4)?.takeIf { it.length == 4 },
    language = language,
    rating = rating?.average,
)

private fun String.toHttps(): String = if (startsWith("http://")) "https://" + removePrefix("http://") else this
