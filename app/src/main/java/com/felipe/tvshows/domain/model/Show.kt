package com.felipe.tvshows.domain.model

/**
 * Modelo de domínio: é o que a UI enxerga. Não tem nenhuma anotação de JSON nem de Retrofit,
 * então se a API mudar só o DTO e o mapper mudam (igual separar Entity de DTO no Spring).
 *
 * `imageUrl` e `summaryHtml` podem vir nulos do TVmaze, por isso são `String?`.
 * Em Kotlin o compilador obriga a tratar o null: não existe NullPointerException "surpresa".
 */
data class Show(
    val id: Int,
    val name: String,
    val imageUrl: String?,
    val summaryHtml: String?,
    val url: String,
    val genres: List<String> = emptyList(),
    val premieredYear: String? = null,
    val language: String? = null,
    val rating: Double? = null,
    val streamingOptions: List<StreamingOption> = emptyList(),
    /** O `weight` do TVmaze (0 a 100). Ordena o "Top 10" e os recomendados. */
    val popularity: Int? = null,
    /** Onde passa: o streaming (`webChannel`, ex.: "Disney+") ou, sem ele, a emissora (`network`). */
    val channel: String? = null,
)

/** Um lugar onde a série pode ser assistida (canal web ou emissora) e o link para abrir. */
data class StreamingOption(
    val name: String,
    val url: String,
)

