package br.com.agibankcase.backend.web

import org.springframework.http.HttpStatus

/** Erro de negócio que vira uma resposta HTTP `{"detail": "..."}`. */
class ApiException(val status: HttpStatus, override val message: String) : RuntimeException(message)
