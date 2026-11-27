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

/** Uma página do catálogo para a seção "Explorar". `null` = acabou o catálogo. */
class GetCatalogPageUseCase(private val repository: ShowRepository) {
    suspend operator fun invoke(page: Int): List<Show>? = repository.getCatalogPage(page)
}

/** Easter egg: as séries favoritas do autor no carrossel do topo. */
class GetFavoriteShowsUseCase(private val repository: ShowRepository) {
    suspend operator fun invoke(): List<Show> = repository.getFavorites(FAVORITES)

    companion object {
        val FAVORITES = listOf("Silo", "Severance", "Ted Lasso", "Nocturne", "Dark", "La Casa de Papel")
    }
}
