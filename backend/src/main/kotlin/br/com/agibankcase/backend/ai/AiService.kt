package br.com.agibankcase.backend.ai

import br.com.agibankcase.backend.config.AppProperties
import br.com.agibankcase.backend.ratelimit.DailyQuota
import br.com.agibankcase.backend.web.ApiException
import com.github.benmanes.caffeine.cache.Cache
import com.github.benmanes.caffeine.cache.Caffeine
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service

/**
 * Regras em volta da IA. Fluxo de cada chamada:
 *
 * 1. Tem no cache (mesma série + idioma)? Devolve na hora, sem custo e sem gastar
 *    o limite do aparelho (`cached: true`).
 * 2. Ainda há cota hoje para o aparelho, para o IP e no total do serviço? Se não, 429.
 *    (O device id pode ser forjado por quem ler o código público; o limite por IP
 *    e o teto global seguram o gasto mesmo assim.)
 * 3. Chama o Claude, guarda no cache e só então desconta das cotas
 *    (se a IA falhar, o usuário não perde uma tentativa).
 */
@Service
class AiService(private val ai: AiClient, props: AppProperties) {

    private data class Key(val kind: String, val showId: Int, val language: String)

    private val cache: Cache<Key, Any> = Caffeine.newBuilder()
        .expireAfterWrite(props.anthropic.cacheTtl)
        .maximumSize(10_000)
        .build()

    val perDevice = DailyQuota(props.limits.aiPerDevicePerDay)
    val perIp = DailyQuota(props.limits.aiPerIpPerDay)
    val global = DailyQuota(props.limits.aiGlobalPerDay)

    fun insight(show: ShowInfo, deviceId: String, ip: String): InsightResponse {
        val key = Key("insight", show.showId!!, show.language)
        (cache.getIfPresent(key) as Insight?)?.let { return InsightResponse(it.text, it.verdict, cached = true) }

        val result = guarded(deviceId, ip) { ai.insight(show) }
        cache.put(key, result)
        return InsightResponse(result.text, result.verdict, cached = false)
    }

    fun similar(show: ShowInfo, deviceId: String, ip: String): SimilarResponse {
        val key = Key("similar", show.showId!!, show.language)
        @Suppress("UNCHECKED_CAST")
        (cache.getIfPresent(key) as List<SimilarShow>?)?.let { return SimilarResponse(it, cached = true) }

        val result = guarded(deviceId, ip) { ai.similar(show) }
        cache.put(key, result)
        return SimilarResponse(result, cached = false)
    }

    private fun <T> guarded(deviceId: String, ip: String, call: () -> T): T {
        if (perDevice.remaining(deviceId) <= 0 || perIp.remaining(ip) <= 0 || global.remaining(GLOBAL) <= 0) {
            throw ApiException(HttpStatus.TOO_MANY_REQUESTS, "Limite diário de perguntas à IA atingido")
        }
        val result = try {
            call()
        } catch (e: AiUnavailableException) {
            throw ApiException(HttpStatus.SERVICE_UNAVAILABLE, e.message ?: "IA indisponível")
        }
        perDevice.consume(deviceId)
        perIp.consume(ip)
        global.consume(GLOBAL)
        return result
    }

    /** Usado nos testes. */
    fun resetForTests() {
        cache.invalidateAll()
        listOf(perDevice, perIp, global).forEach { it.reset() }
    }

    private companion object {
        const val GLOBAL = "global"
    }
}
