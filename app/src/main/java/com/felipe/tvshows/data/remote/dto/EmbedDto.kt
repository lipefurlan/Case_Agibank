package com.felipe.tvshows.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/*
 * Resposta de /shows/{id}?embed[]=cast&embed[]=episodes. O TVmaze coloca os dados extras
 * dentro de "_embedded" (padrão HAL). @SerialName mapeia o nome do JSON para o do Kotlin,
 * como o @JsonProperty("_embedded") do Jackson.
 */

@Serializable
data class ShowWithEmbedsDto(
    val id: Int,
    @SerialName("_embedded") val embedded: EmbeddedDto? = null,
)

@Serializable
data class EmbeddedDto(
    val cast: List<CastDto> = emptyList(),
    val episodes: List<EpisodeDto> = emptyList(),
)

@Serializable
data class CastDto(
    val person: PersonDto,
    val character: CharacterDto? = null,
)

@Serializable
data class PersonDto(
    val name: String,
    val image: ImageDto? = null,
)

@Serializable
data class CharacterDto(
    val name: String? = null,
    val image: ImageDto? = null,
)

@Serializable
data class EpisodeDto(
    val season: Int? = null,
    val number: Int? = null,
)
