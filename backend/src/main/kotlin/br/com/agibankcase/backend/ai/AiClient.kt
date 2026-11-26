package br.com.agibankcase.backend.ai

/** A IA não pôde responder (sem chave, erro na Anthropic, recusa...). */
class AiUnavailableException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

/**
 * Contrato de quem fala com a IA. Ter uma interface deixa trocar a implementação
 * real (Claude) por um mock nos testes, sem chamar a API nem gastar dinheiro.
 */
interface AiClient {
    fun insight(show: ShowInfo): Insight
    fun similar(show: ShowInfo): List<SimilarShow>
}
