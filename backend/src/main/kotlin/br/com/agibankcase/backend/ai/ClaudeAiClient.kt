package br.com.agibankcase.backend.ai

import br.com.agibankcase.backend.config.AppProperties
import com.anthropic.client.AnthropicClient
import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.core.JsonValue
import com.anthropic.errors.AnthropicException
import com.anthropic.models.messages.JsonOutputFormat
import com.anthropic.models.messages.MessageCreateParams
import com.anthropic.models.messages.OutputConfig
import com.anthropic.models.messages.StopReason
import com.fasterxml.jackson.databind.DeserializationFeature
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import com.fasterxml.jackson.module.kotlin.readValue
import org.springframework.stereotype.Component
import java.time.Duration

/**
 * Implementação real: chama o Claude pelo SDK oficial da Anthropic.
 *
 * A chave fica só aqui no servidor (ANTHROPIC_API_KEY). O app Android nunca vê a chave.
 * As respostas pedem JSON com schema (structured outputs), então sempre vêm no formato certo.
 */
@Component
class ClaudeAiClient(private val props: AppProperties) : AiClient {

    private val client: AnthropicClient? by lazy {
        // trim(): ao colar a chave no painel do Railway é comum vir um "\n" no fim,
        // e o OkHttp recusa header com quebra de linha (IllegalArgumentException).
        props.anthropic.apiKey.trim().takeIf { it.isNotBlank() }?.let {
            AnthropicOkHttpClient.builder()
                .apiKey(it)
                .timeout(Duration.ofSeconds(30))
                .maxRetries(2)
                .build()
        }
    }

    // Mapper próprio (camelCase), separado do mapper snake_case da API
    private val mapper: ObjectMapper = jacksonObjectMapper()
        .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)

    override fun insight(show: ShowInfo): Insight {
        val json = ask(
            system = Prompts.insightSystem(show.language),
            show = show,
            maxTokens = 800, // teto baixo: resposta curta e custo previsível
            schema = mapOf(
                "type" to "object",
                "properties" to mapOf(
                    "verdict" to mapOf("type" to "string", "enum" to listOf("yes", "maybe", "skip")),
                    "text" to mapOf("type" to "string"),
                ),
                "required" to listOf("verdict", "text"),
                "additionalProperties" to false,
            ),
        )
        val insight = mapper.readValue<Insight>(json)
        if (insight.text.isBlank()) throw AiUnavailableException("A IA respondeu vazio")
        return insight.copy(text = insight.text.trim())
    }

    override fun similar(show: ShowInfo): List<SimilarShow> {
        val json = ask(
            system = Prompts.similarSystem(show.language),
            show = show,
            maxTokens = 1200,
            schema = mapOf(
                "type" to "object",
                "properties" to mapOf(
                    "suggestions" to mapOf(
                        "type" to "array",
                        "items" to mapOf(
                            "type" to "object",
                            "properties" to mapOf(
                                "name" to mapOf("type" to "string"),
                                "reason" to mapOf("type" to "string"),
                            ),
                            "required" to listOf("name", "reason"),
                            "additionalProperties" to false,
                        ),
                    ),
                ),
                "required" to listOf("suggestions"),
                "additionalProperties" to false,
            ),
        )
        return mapper.readValue<SimilarList>(json).suggestions.take(5)
    }

    private data class SimilarList(val suggestions: List<SimilarShow>)

    /** Faz a chamada e devolve o texto JSON da resposta. */
    private fun ask(system: String, show: ShowInfo, maxTokens: Long, schema: Map<String, Any>): String {
        val api = client ?: throw AiUnavailableException("ANTHROPIC_API_KEY não configurada")

        val format = JsonOutputFormat.builder()
            .schema(
                JsonOutputFormat.Schema.builder()
                    .apply { schema.forEach { (k, v) -> putAdditionalProperty(k, JsonValue.from(v)) } }
                    .build(),
            )
            .build()

        val params = MessageCreateParams.builder()
            .model(props.anthropic.model)
            .maxTokens(maxTokens)
            // effort LOW: pergunta simples e resposta curta, gasta menos tokens
            .outputConfig(OutputConfig.builder().effort(OutputConfig.Effort.LOW).format(format).build())
            .system(system)
            .addUserMessage(Prompts.describe(show))
            .build()

        val response = try {
            api.messages().create(params)
        } catch (e: AnthropicException) { // rede, 429, 5xx, 4xx...
            throw AiUnavailableException("Erro ao chamar a IA: ${e.javaClass.simpleName}", e)
        } catch (e: IllegalArgumentException) { // config inválida (ex.: header malformado)
            throw AiUnavailableException("Erro ao chamar a IA: ${e.javaClass.simpleName}", e)
        }

        when (response.stopReason().orElse(null)) {
            StopReason.REFUSAL -> throw AiUnavailableException("A IA não quis responder sobre esta série")
            StopReason.MAX_TOKENS -> throw AiUnavailableException("A resposta da IA veio incompleta")
            else -> Unit
        }
        return response.content()
            .mapNotNull { block -> block.text().orElse(null)?.text() }
            .joinToString("")
            .ifBlank { throw AiUnavailableException("A IA respondeu vazio") }
    }
}
