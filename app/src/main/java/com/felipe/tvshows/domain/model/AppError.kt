package com.felipe.tvshows.domain.model

/**
 * Tipo do erro, sem texto. O ViewModel não conhece Context nem strings.xml;
 * quem escolhe a frase (em PT ou EN) é a tela.
 */
enum class ErrorKind {
    NETWORK,

    /** HTTP 429: o TVmaze limita cerca de 20 chamadas a cada 10 segundos por IP. */
    RATE_LIMIT,
    SERVER,
    UNKNOWN,
}
