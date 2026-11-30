package com.felipe.tvshows.util

import com.felipe.tvshows.domain.model.ErrorKind
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException

/**
 * Traduz a exceção técnica para um tipo de erro que a tela sabe explicar.
 * - IOException: sem internet, DNS, timeout (ex.: modo avião gera UnknownHostException).
 * - HttpException 429: muitas chamadas seguidas (limite de taxa do TVmaze).
 * - HttpException: o servidor respondeu 4xx/5xx.
 * - SerializationException: veio um JSON que não esperávamos.
 */
fun Throwable.toErrorKind(): ErrorKind = when (this) {
    is IOException -> ErrorKind.NETWORK
    is HttpException -> if (code() == HTTP_TOO_MANY_REQUESTS) ErrorKind.RATE_LIMIT else ErrorKind.SERVER
    is SerializationException -> ErrorKind.SERVER
    else -> ErrorKind.UNKNOWN
}

/** HTTP 429 Too Many Requests: usado aqui, no retry do repositório e no backend. */
internal const val HTTP_TOO_MANY_REQUESTS = 429
