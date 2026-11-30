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
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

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
    private val daysBack: Int = 7,
    private val rateLimitBackoffMs: Long = 1_000,
) : ShowRepository {

    // Mutex = um "synchronized" para coroutines: protege o mapa de acessos simultâneos.
    private val mutex = Mutex()
    private val cache = LinkedHashMap<Int, Show>()
    private val extrasCache = HashMap<Int, ShowExtras>()
    private var airingThisWeek: List<Show>? = null

    override suspend fun searchShows(query: String): List<Show> = withContext(ioDispatcher) {
        val shows = api.searchShows(query).map { it.show.toDomain() }
        mutex.withLock { shows.forEach { cache[it.id] = it } }
        shows
    }

    override suspend fun getAiringThisWeek(): List<Show> {
        mutex.withLock { airingThisWeek }?.let { return it }
        return withContext(ioDispatcher) {
            // 7 dias x (TV + streaming) = 14 chamadas. O semáforo deixa só 3 no ar ao mesmo tempo,
            // para não estourar o limite de pedidos do TVmaze (e não atrasar a busca principal).
            val gate = Semaphore(3)
            val days = coroutineScope {
                lastDays(daysBack).flatMap { date ->
                    listOf(
                        async { gate.withPermit { runCatching { retryOnRateLimit { api.getSchedule(country = "US", date = date) } } } },
                        async { gate.withPermit { runCatching { retryOnRateLimit { api.getWebSchedule(date = date) } } } },
                    )
                }.awaitAll()
            }
            // Um dia que falhou só fica de fora. Se TODOS falharem, aí sim é erro.
            if (days.all { it.isFailure }) throw days.first().exceptionOrNull()!!
            val shows = days.flatMap { it.getOrDefault(emptyList()) }
                .mapNotNull { it.anyShow?.toDomain() }
                .filter { it.imageUrl != null }
                .distinctBy { it.id } // uma série com vários episódios na semana aparece várias vezes
                .sortedWith(compareByDescending<Show> { it.popularity ?: 0 }.thenByDescending { it.rating ?: 0.0 })
            mutex.withLock {
                airingThisWeek = shows
                shows.forEach { cache.putIfAbsent(it.id, it) }
            }
            shows
        }
    }

    override suspend fun getFavorites(names: List<String>): List<Show> = withContext(ioDispatcher) {
        // async = dispara as buscas em paralelo; awaitAll espera todas (como Promise.all).
        val shows = coroutineScope {
            names.map { name ->
                async { runCatching { retryOnRateLimit { api.singleSearch(name) }.toDomain() }.getOrNull() }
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

    /**
     * Extras (carrossel e Top 10) fazem várias chamadas seguidas. Se o TVmaze responder 429
     * (muitas chamadas em 10 s), espera um pouco e tenta de novo, até 2 vezes. Outros erros sobem direto.
     */
    private suspend fun <T> retryOnRateLimit(block: suspend () -> T): T {
        repeat(MAX_RATE_LIMIT_RETRIES) { attempt ->
            try {
                return block()
            } catch (e: HttpException) {
                if (e.code() != HTTP_TOO_MANY_REQUESTS) throw e
                delay(rateLimitBackoffMs * (attempt + 1))
            }
        }
        return block()
    }

    private companion object {
        const val HTTP_TOO_MANY_REQUESTS = 429
        const val MAX_RATE_LIMIT_RETRIES = 2
    }
}

/**
 * Hoje e os dias anteriores no formato do TVmaze ("2026-11-27"), do mais recente para o mais antigo.
 * Usa Calendar em vez de java.time porque o app roda a partir do Android 7 (API 24).
 */
internal fun lastDays(count: Int, now: Calendar = Calendar.getInstance()): List<String> {
    val format = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val day = now.clone() as Calendar
    return List(count) {
        format.format(day.time).also { day.add(Calendar.DAY_OF_YEAR, -1) }
    }
}
