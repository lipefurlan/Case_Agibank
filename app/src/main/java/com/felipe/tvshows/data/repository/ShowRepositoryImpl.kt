package com.felipe.tvshows.data.repository

import com.felipe.tvshows.data.mapper.toDomain
import com.felipe.tvshows.data.mapper.toExtras
import com.felipe.tvshows.data.remote.TvMazeApi
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.model.ShowExtras
import com.felipe.tvshows.domain.repository.ShowRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException

/**
 * Implementação que fala com o TVmaze e guarda a última busca em memória.
 *
 * O cache é o que permite o detalhe abrir instantâneo, recebendo só o `showId`:
 * a lista já trouxe todos os dados, então não precisamos de uma segunda chamada.
 *
 * `ioDispatcher` é injetado (em vez de usar Dispatchers.IO direto) para o teste poder trocar.
 */
class ShowRepositoryImpl(
    private val api: TvMazeApi,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ShowRepository {

    // Mutex = um "synchronized" para coroutines: protege o mapa de acessos simultâneos.
    private val mutex = Mutex()
    private val cache = LinkedHashMap<Int, Show>()
    private val extrasCache = HashMap<Int, ShowExtras>()

    override suspend fun searchShows(query: String): List<Show> = withContext(ioDispatcher) {
        val shows = api.searchShows(query).map { it.show.toDomain() }
        mutex.withLock { shows.forEach { cache[it.id] = it } }
        shows
    }

    override suspend fun getCatalogPage(page: Int): List<Show>? = withContext(ioDispatcher) {
        val dtos = try {
            api.getShowsPage(page)
        } catch (e: HttpException) {
            // 404 = não há mais páginas. Qualquer outro código é erro de verdade.
            if (e.code() == 404) return@withContext null else throw e
        }
        val shows = dtos.map { it.toDomain() }.filter { it.imageUrl != null }
        mutex.withLock { shows.forEach { cache[it.id] = it } }
        shows
    }

    override suspend fun getFavorites(names: List<String>): List<Show> = withContext(ioDispatcher) {
        // async = dispara as buscas em paralelo; awaitAll espera todas (como Promise.all).
        val shows = coroutineScope {
            names.map { name ->
                async { runCatching { api.singleSearch(name).toDomain() }.getOrNull() }
            }.awaitAll()
        }.filterNotNull().distinctBy { it.id }
        mutex.withLock { shows.forEach { cache[it.id] = it } }
        shows
    }

    override suspend fun getShow(id: Int): Show {
        mutex.withLock { cache[id] }?.let { return it }
        return withContext(ioDispatcher) {
            api.getShow(id).toDomain().also { show -> mutex.withLock { cache[id] = show } }
        }
    }

    override suspend fun getShowExtras(id: Int): ShowExtras {
        mutex.withLock { extrasCache[id] }?.let { return it }
        return withContext(ioDispatcher) {
            api.getShowWithEmbeds(id).toExtras().also { extras -> mutex.withLock { extrasCache[id] = extras } }
        }
    }

    override suspend fun cachedShows(): List<Show> = mutex.withLock { cache.values.toList() }
}
