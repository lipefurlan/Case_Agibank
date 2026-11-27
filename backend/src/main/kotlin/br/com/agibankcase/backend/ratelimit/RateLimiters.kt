package br.com.agibankcase.backend.ratelimit

import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.ArrayDeque
import java.util.concurrent.ConcurrentHashMap

/**
 * Limites de uso em memória. Simples de propósito: valem para 1 instância no Railway
 * e zeram quando o serviço reinicia. Com várias instâncias, o próximo passo seria
 * guardar os contadores no Postgres ou num Redis.
 */

/** N usos por chave (aparelho, IP...) por dia, em UTC. */
class DailyQuota(private val limit: Int, private val clock: Clock = Clock.systemUTC()) {
    private val counts = ConcurrentHashMap<Pair<String, LocalDate>, Int>()

    private fun today(): LocalDate = LocalDate.now(clock.withZone(ZoneOffset.UTC))

    fun remaining(key: String): Int = (limit - (counts[key to today()] ?: 0)).coerceAtLeast(0)

    fun consume(key: String) {
        counts.merge(key to today(), 1, Int::plus)
    }

    fun reset() = counts.clear()
}

/** N chamadas por chave dentro de uma janela de tempo (ex.: 10 por minuto). */
class SlidingWindowLimiter(
    private val limit: Int,
    private val windowMillis: Long = 60_000,
    private val clock: Clock = Clock.systemUTC(),
) {
    private val hits = ConcurrentHashMap<String, ArrayDeque<Long>>()

    fun allow(key: String): Boolean {
        val now = clock.millis()
        val queue = hits.computeIfAbsent(key) { ArrayDeque() }
        synchronized(queue) {
            while (queue.isNotEmpty() && now - queue.first() > windowMillis) queue.removeFirst()
            if (queue.size >= limit) return false
            queue.addLast(now)
            return true
        }
    }

    fun reset() = hits.clear()
}
