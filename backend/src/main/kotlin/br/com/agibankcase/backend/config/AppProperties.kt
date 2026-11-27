package br.com.agibankcase.backend.config

import org.springframework.boot.context.properties.ConfigurationProperties
import java.time.Duration

/**
 * Configurações do app, lidas do application.yml / variáveis de ambiente.
 * Igual ao @ConfigurationProperties que você já usa no Spring.
 */
@ConfigurationProperties(prefix = "app")
data class AppProperties(
    val anthropic: Anthropic = Anthropic(),
    val limits: Limits = Limits(),
) {
    data class Anthropic(
        val apiKey: String = "",
        val model: String = "claude-haiku-5-5",
        val cacheTtl: Duration = Duration.ofHours(24),
    )

    data class Limits(
        val aiPerDevicePerDay: Int = 20,
        // Device id pode ser forjado, então também limitamos por IP e um teto global
        val aiPerIpPerDay: Int = 60,
        val aiGlobalPerDay: Int = 1000,
        val reviewWritesPerMinute: Int = 10,
    )
}
