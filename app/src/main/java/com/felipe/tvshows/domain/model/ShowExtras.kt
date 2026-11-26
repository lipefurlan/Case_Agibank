package com.felipe.tvshows.domain.model

/**
 * Dados "a mais" do detalhe, que a busca não traz: elenco e contagem de episódios.
 * Vêm de outra chamada (/shows/{id} com embed). Se ela falhar, o detalhe continua normal.
 */
data class ShowExtras(
    val cast: List<CastMember>,
    val episodeCount: Int,
    val seasonCount: Int,
)

data class CastMember(
    val name: String,
    val character: String?,
    val imageUrl: String?,
)
