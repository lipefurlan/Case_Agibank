package com.felipe.tvshows.presentation.list

import com.felipe.tvshows.domain.model.Show

/** O que o carrossel do topo mostra e com qual rótulo. */
data class HeroSelection(val shows: List<Show>, val fromSearch: Boolean)

/** Máximo de séries no carrossel quando ele usa a busca. */
const val HERO_MAX = 6

/**
 * O carrossel do topo é a vitrine das séries favoritas do autor (easter egg), independente da busca.
 * Só se as favoritas não carregarem (ex.: TVmaze fora), ele usa as séries da busca com pôster,
 * das mais bem avaliadas para as menos.
 *
 * Função pura (sem Compose nem Android): dá para testar na JVM como um método estático em Java.
 */
fun selectHeroShows(results: List<Show>, favorites: List<Show>): HeroSelection {
    if (favorites.isNotEmpty()) return HeroSelection(favorites, fromSearch = false)
    val withPoster = results.filter { it.imageUrl != null }.ifEmpty { results }
    return HeroSelection(
        withPoster.sortedByDescending { it.rating ?: -1.0 }.take(HERO_MAX),
        fromSearch = true,
    )
}
