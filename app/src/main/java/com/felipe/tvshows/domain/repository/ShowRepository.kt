package com.felipe.tvshows.domain.repository

import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.model.ShowExtras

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
     * Séries com episódio nos últimos 7 dias (TV dos EUA + streamings), sem repetidas, só com pôster,
     * da mais popular para a menos (empate: maior nota). Guardada em memória depois da primeira chamada.
     * Lança exceção só se todas as chamadas falharem.
     */
    suspend fun getAiringThisWeek(): List<Show>

    /**
     * Séries favoritas do autor, buscadas pelo nome (easter egg do carrossel do topo).
     * Nunca lança exceção: as que falharem simplesmente ficam de fora.
     */
    suspend fun getFavorites(names: List<String>): List<Show>

    /** Devolve uma série pelo id: primeiro da memória, senão da API. */
    suspend fun getShow(id: Int): Show

    /** Elenco e episódios da série (uma chamada extra, guardada em memória depois). */
    suspend fun getShowExtras(id: Int): ShowExtras

    /** Séries que já estão em memória (da busca e das favoritas), para sugerir parecidas. */
    suspend fun cachedShows(): List<Show>
}
