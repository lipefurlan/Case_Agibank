package com.felipe.tvshows.domain.repository

import com.felipe.tvshows.domain.model.Show

/**
 * Contrato do repositório (como uma interface de Service no Spring).
 * O ViewModel depende desta interface, não da implementação: no teste trocamos por um mock.
 *
 * Funções `suspend` são assíncronas mas se leem como código síncrono. Por baixo, a coroutine
 * "pausa" esperando a rede sem travar a thread (parecido com async/await do TypeScript).
 */
interface ShowRepository {
    /** Busca as séries pelo termo. Lança exceção em caso de falha de rede/servidor. */
    suspend fun searchShows(query: String): List<Show>

    /**
     * Séries favoritas do autor, buscadas pelo nome (easter egg do leque do topo).
     * Nunca lança exceção: as que falharem simplesmente ficam de fora.
     */
    suspend fun getFavorites(names: List<String>): List<Show>

    /** Devolve uma série pelo id: primeiro da memória, senão da API. */
    suspend fun getShow(id: Int): Show
}
