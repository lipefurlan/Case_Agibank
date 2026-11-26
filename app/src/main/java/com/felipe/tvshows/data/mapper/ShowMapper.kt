package com.felipe.tvshows.data.mapper

import com.felipe.tvshows.data.remote.dto.ShowDto
import com.felipe.tvshows.data.remote.dto.ShowWithEmbedsDto
import com.felipe.tvshows.domain.model.CastMember
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.model.ShowExtras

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

/** Elenco (até [MAX_CAST] pessoas) e contagem de episódios e temporadas. */
fun ShowWithEmbedsDto.toExtras(): ShowExtras {
    val cast = embedded?.cast.orEmpty()
        .distinctBy { it.person.name } // a mesma pessoa pode fazer dois personagens
        .take(MAX_CAST)
        .map { item ->
            CastMember(
                name = item.person.name,
                character = item.character?.name?.takeIf { it.isNotBlank() },
                // Sem foto da pessoa, usa a do personagem; sem as duas, a tela mostra as iniciais.
                imageUrl = (item.person.image?.medium ?: item.character?.image?.medium)?.toHttps(),
            )
        }
    val episodes = embedded?.episodes.orEmpty()
    return ShowExtras(
        cast = cast,
        episodeCount = episodes.size,
        seasonCount = episodes.mapNotNull { it.season }.distinct().size,
    )
}

private const val MAX_CAST = 12

private fun String.toHttps(): String = if (startsWith("http://")) "https://" + removePrefix("http://") else this
