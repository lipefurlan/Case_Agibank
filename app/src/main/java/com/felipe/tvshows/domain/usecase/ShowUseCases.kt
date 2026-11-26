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

/** Easter egg: as séries favoritas do autor no leque do topo. */
class GetFavoriteShowsUseCase(private val repository: ShowRepository) {
    suspend operator fun invoke(): List<Show> = repository.getFavorites(FAVORITES)

    companion object {
        val FAVORITES = listOf("Silo", "Severance", "Ted Lasso", "Nocturne", "Dark", "La Casa de Papel")
    }
}
