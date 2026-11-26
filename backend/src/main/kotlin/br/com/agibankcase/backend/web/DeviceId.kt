package br.com.agibankcase.backend.web

import org.springframework.core.MethodParameter
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Component
import org.springframework.web.bind.support.WebDataBinderFactory
import org.springframework.web.context.request.NativeWebRequest
import org.springframework.web.method.support.HandlerMethodArgumentResolver
import org.springframework.web.method.support.ModelAndViewContainer

/**
 * Marca um parâmetro do controller que deve receber o header X-Device-Id já validado.
 *
 * Não é login: é o UUID que o app gera na primeira abertura, para identificar o aparelho
 * de forma anônima ("1 review por aparelho" e limite de uso da IA).
 */
@Target(AnnotationTarget.VALUE_PARAMETER)
@Retention(AnnotationRetention.RUNTIME)
annotation class DeviceId

@Component
class DeviceIdResolver : HandlerMethodArgumentResolver {

    override fun supportsParameter(parameter: MethodParameter) =
        parameter.hasParameterAnnotation(DeviceId::class.java)

    override fun resolveArgument(
        parameter: MethodParameter,
        mavContainer: ModelAndViewContainer?,
        webRequest: NativeWebRequest,
        binderFactory: WebDataBinderFactory?,
    ): String {
        val value = webRequest.getHeader(HEADER)
        if (value == null || !VALID.matches(value)) {
            throw ApiException(HttpStatus.BAD_REQUEST, "Header X-Device-Id ausente ou inválido")
        }
        return value
    }

    companion object {
        const val HEADER = "X-Device-Id"
        private val VALID = Regex("^[A-Za-z0-9-]{8,64}$")
    }
}
