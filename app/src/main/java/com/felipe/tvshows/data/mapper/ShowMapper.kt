package com.felipe.tvshows.data.mapper

import com.felipe.tvshows.data.remote.dto.ChannelDto
import com.felipe.tvshows.data.remote.dto.ShowDto
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.model.StreamingOption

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
    streamingOptions = streamingOptions(),
)

/**
 * Onde assistir. O TVmaze não tem uma lista de provedores de streaming: ele só traz
 * `webChannel` (ex.: Netflix, Globoplay) e `network` (ex.: BBC One). Montamos a lista com
 * o que existir, nessa ordem, ignorando quem não tem link. Sem nenhum link de canal,
 * caímos no `officialSite` da série. Links repetidos aparecem uma vez só.
 */
internal fun ShowDto.streamingOptions(): List<StreamingOption> {
    val options = listOfNotNull(
        webChannel?.toOption(),
        network?.toOption(),
    ).ifEmpty {
        listOfNotNull(officialSite?.let { site -> StreamingOption(name = hostName(site), url = site.toHttps()) })
    }
    return options.distinctBy { it.url.trimEnd('/') }
}

private fun ChannelDto.toOption(): StreamingOption? {
    val site = officialSite?.takeIf { it.isNotBlank() } ?: return null
    return StreamingOption(name = name ?: hostName(site), url = site.toHttps())
}

private fun String.toHttps(): String = if (startsWith("http://")) "https://" + removePrefix("http://") else this

/** "https://www.netflix.com/title/123" -> "netflix.com" */
internal fun hostName(url: String): String =
    url.substringAfter("://").substringBefore('/').removePrefix("www.")
