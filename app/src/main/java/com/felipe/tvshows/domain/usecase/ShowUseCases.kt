package com.felipe.tvshows.domain.usecase

import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.model.ShowExtras
import com.felipe.tvshows.domain.repository.ShowRepository

/*
 * Casos de uso (Clean Architecture): cada classe é UMA ação de negócio que a tela pode pedir.
 * Aqui eles são finos (só repassam ao repositório), mas dão um lugar certo para regra de
 * negócio crescer sem inchar o ViewModel. `operator fun invoke` permite chamar como função:
 *   searchShows("postman")  em vez de  searchShows.execute("postman")
 */

class SearchShowsUseCase(private val repository: ShowRepository) {
    suspend operator fun invoke(query: String): List<Show> = repository.searchShows(query.trim())
}

class GetShowUseCase(private val repository: ShowRepository) {
    suspend operator fun invoke(id: Int): Show = repository.getShow(id)
}

class GetShowExtrasUseCase(private val repository: ShowRepository) {
    suspend operator fun invoke(id: Int): ShowExtras = repository.getShowExtras(id)
}

/**
 * "Parecidas com esta": regra de negócio de verdade, por isso mora no caso de uso.
 * Pega as séries já carregadas, fica com as que dividem pelo menos um gênero e ordena por
 * quantos gêneros em comum (depois pela nota). Não faz chamada de rede.
 */
class GetSimilarShowsUseCase(private val repository: ShowRepository) {
    suspend operator fun invoke(show: Show, limit: Int = 6): List<Show> {
        if (show.genres.isEmpty()) return emptyList()
        return repository.cachedShows()
            .asSequence()
            .filter { it.id != show.id }
            .map { it to it.genres.count { genre -> genre in show.genres } }
            .filter { (_, shared) -> shared > 0 }
            .sortedWith(compareByDescending<Pair<Show, Int>> { it.second }.thenByDescending { it.first.rating ?: 0.0 })
            .map { it.first }
            .take(limit)
            .toList()
    }
}

/**
 * Séries com episódio nos últimos 7 dias, da mais popular para a menos. A tela usa as 10 primeiras no
 * "Top 10 da semana" e a lista inteira como base para os recomendados.
 */
class GetAiringThisWeekUseCase(private val repository: ShowRepository) {
    suspend operator fun invoke(): List<Show> = repository.getAiringThisWeek()
}

/**
 * "Recomendados para a sua busca": completa a lista até [total] séries.
 *
 * Conta quantas vezes cada gênero aparece nos resultados (busca por "postman" = muito
 * Children e Comedy). Cada candidata ganha a soma dos pesos dos seus gêneros; empate se
 * resolve pela popularidade. Fica de fora quem já está nos resultados, quem não divide gênero
 * e quem é de um idioma que não aparece na busca (buscou em inglês, não recomenda anime chinês).
 * É uma função pura (sem rede), então o teste é direto.
 */
class RecommendShowsUseCase {
    operator fun invoke(results: List<Show>, candidates: List<Show>, total: Int = MAX_LIST): List<Show> {
        val slots = total - results.size
        if (slots <= 0) return emptyList()
        val genreWeight = results.flatMap { it.genres }.groupingBy { it }.eachCount()
        if (genreWeight.isEmpty()) return emptyList()
        val taken = results.mapTo(HashSet()) { it.id }
        val languages = results.mapNotNullTo(HashSet()) { it.language }
        return candidates
            .asSequence()
            .filter { it.id !in taken }
            .filter { languages.isEmpty() || it.language in languages }
            .map { it to it.genres.sumOf { genre -> genreWeight[genre] ?: 0 } }
            .filter { (_, score) -> score > 0 }
            .sortedWith(compareByDescending<Pair<Show, Int>> { it.second }.thenByDescending { it.first.popularity ?: 0 })
            .map { it.first }
            .distinctBy { it.id }
            .take(slots)
            .toList()
    }

    companion object {
        /** Resultados + recomendados nunca passam disso. */
        const val MAX_LIST = 20
    }
}

/** Easter egg: as séries favoritas do autor no carrossel do topo. */
class GetFavoriteShowsUseCase(private val repository: ShowRepository) {
    suspend operator fun invoke(): List<Show> = repository.getFavorites(FAVORITES)

    companion object {
        val FAVORITES = listOf("Silo", "Severance", "Ted Lasso", "Nocturne", "Dark", "La Casa de Papel")
    }
}
