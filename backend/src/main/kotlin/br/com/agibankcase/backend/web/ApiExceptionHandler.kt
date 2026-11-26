package br.com.agibankcase.backend.web

import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice
import org.springframework.web.method.annotation.HandlerMethodValidationException
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException

data class ErrorBody(val detail: String)

/**
 * Padroniza os erros da API no formato `{"detail": "mensagem"}`.
 * Validação de corpo/parâmetros responde 422 (Unprocessable Entity).
 */
@RestControllerAdvice
class ApiExceptionHandler {

    @ExceptionHandler(ApiException::class)
    fun api(e: ApiException) = ResponseEntity.status(e.status).body(ErrorBody(e.message))

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun invalidBody(e: MethodArgumentNotValidException): ResponseEntity<ErrorBody> {
        val msg = e.bindingResult.fieldErrors.joinToString("; ") { "${it.field}: ${it.defaultMessage}" }
        return unprocessable(msg.ifBlank { "Corpo inválido" })
    }

    @ExceptionHandler(HandlerMethodValidationException::class)
    fun invalidParam(e: HandlerMethodValidationException) = unprocessable("Parâmetro inválido")

    @ExceptionHandler(MethodArgumentTypeMismatchException::class)
    fun typeMismatch(e: MethodArgumentTypeMismatchException) = unprocessable("Parâmetro inválido: ${e.name}")

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun unreadable(e: HttpMessageNotReadableException) = unprocessable("JSON inválido ou campo obrigatório ausente")

    private fun unprocessable(msg: String) =
        ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY).body(ErrorBody(msg))
}
