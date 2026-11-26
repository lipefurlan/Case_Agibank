package com.felipe.tvshows.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * DTOs: espelham o JSON do TVmaze campo a campo (como uma classe com @JsonProperty no Jackson).
 * Tudo que pode faltar é nullable com default = null, assim um campo ausente não quebra o parse.
 *
 * Exemplo de item de https://api.tvmaze.com/search/shows?q=postman :
 * { "score": 0.9, "show": { "id": 9551, "name": "Postman Pat", "image": { "medium": "..." }, ... } }
 */

@Serializable
data class SearchResultDto(
    val score: Double? = null,
    val show: ShowDto,
)

@Serializable
data class ShowDto(
    val id: Int,
    val name: String,
    val url: String? = null,
    val summary: String? = null,
    val image: ImageDto? = null,
    val genres: List<String> = emptyList(),
    val premiered: String? = null,
    val language: String? = null,
    val rating: RatingDto? = null,
    val officialSite: String? = null,
    val network: ChannelDto? = null,
    @SerialName("webChannel") val webChannel: ChannelDto? = null,
)

@Serializable
data class ImageDto(
    val medium: String? = null,
    val original: String? = null,
)

@Serializable
data class RatingDto(
    val average: Double? = null,
)

/** `network` (TV aberta/cabo) e `webChannel` (streaming) têm o mesmo formato no TVmaze. */
@Serializable
data class ChannelDto(
    val id: Int? = null,
    val name: String? = null,
    val officialSite: String? = null,
)
