package com.felipe.tvshows.presentation.list

import com.felipe.tvshows.domain.model.Show

/** O que o carrossel do topo mostra e com qual rótulo. */
data class HeroSelection(val shows: List<Show>, val fromSearch: Boolean)

/** Máximo de séries no carrossel. */
const val HERO_MAX = 6

/** Abaixo disso a busca não rende um carrossel bonito, e usamos as favoritas. */
private const val HERO_MIN_FROM_SEARCH = 3

/**
 * Escolhe as séries do carrossel a partir da busca atual: as que têm pôster, das mais bem
 * avaliadas para as menos (sem nota vai para o fim). Assim o topo muda junto com a busca.
 * Se a busca tiver poucas séries com pôster, cai para as favoritas; sem favoritas, usa o que tiver.
 *
 * Função pura (sem Compose nem Android): dá para testar na JVM como um método estático em Java.
 */
fun selectHeroShows(results: List<Show>, favorites: List<Show>): HeroSelection {
    val fromSearch = results
        .filter { it.imageUrl != null }
        .sortedByDescending { it.rating ?: -1.0 }
        .take(HERO_MAX)
    return when {
        fromSearch.size >= HERO_MIN_FROM_SEARCH -> HeroSelection(fromSearch, fromSearch = true)
        favorites.isNotEmpty() -> HeroSelection(favorites, fromSearch = false)
        else -> HeroSelection(results.take(HERO_MAX), fromSearch = true)
    }
}
