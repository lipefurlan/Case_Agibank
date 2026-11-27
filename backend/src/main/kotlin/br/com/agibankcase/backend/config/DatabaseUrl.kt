package br.com.agibankcase.backend.config

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/** Converte a DATABASE_URL do Railway (postgresql://...) para as propriedades do Spring. */
data class DatabaseUrl(val jdbcUrl: String, val username: String?, val password: String?) {

    fun applyAsSystemProperties() {
        System.setProperty("spring.datasource.url", jdbcUrl)
        username?.let { System.setProperty("spring.datasource.username", it) }
        password?.let { System.setProperty("spring.datasource.password", it) }
    }

    companion object {
        fun fromEnv(raw: String?): DatabaseUrl? {
            if (raw.isNullOrBlank()) return null
            if (raw.startsWith("jdbc:")) return DatabaseUrl(raw, null, null)
            if (!raw.startsWith("postgres://") && !raw.startsWith("postgresql://")) return null

            val uri = URI(raw)
            val (user, pass) = uri.rawUserInfo?.split(":", limit = 2)
                ?.map { URLDecoder.decode(it, StandardCharsets.UTF_8) }
                ?.let { it[0] to it.getOrNull(1) }
                ?: (null to null)
            val port = if (uri.port == -1) 5432 else uri.port
            val query = uri.rawQuery?.let { "?$it" } ?: ""
            return DatabaseUrl("jdbc:postgresql://${uri.host}:$port${uri.rawPath}$query", user, pass)
        }
    }
}
