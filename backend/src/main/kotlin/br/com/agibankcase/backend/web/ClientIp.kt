package br.com.agibankcase.backend.web

import jakarta.servlet.http.HttpServletRequest

/**
 * IP de quem chamou. No Railway a requisição passa por um proxy, então o IP real
 * vem no header X-Real-IP (ou no último item do X-Forwarded-For).
 */
object ClientIp {
    fun of(request: HttpServletRequest): String {
        request.getHeader("X-Real-IP")?.takeIf { it.isNotBlank() }?.let { return it.trim() }
        request.getHeader("X-Forwarded-For")?.takeIf { it.isNotBlank() }?.let {
            return it.split(",").last().trim()
        }
        return request.remoteAddr ?: "unknown"
    }
}
