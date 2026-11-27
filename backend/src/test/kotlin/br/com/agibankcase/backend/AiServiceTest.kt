package br.com.agibankcase.backend

import br.com.agibankcase.backend.ai.AiClient
import br.com.agibankcase.backend.ai.AiService
import br.com.agibankcase.backend.ai.AiUnavailableException
import br.com.agibankcase.backend.ai.Insight
import br.com.agibankcase.backend.ai.ShowInfo
import br.com.agibankcase.backend.ai.Verdict
import br.com.agibankcase.backend.config.AppProperties
import br.com.agibankcase.backend.web.ApiException
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.springframework.http.HttpStatus

/** Teste de unidade puro (sem Spring): a IA é um mock do MockK. */
class AiServiceTest {

    private val ai = mockk<AiClient>()
    private val props = AppProperties(limits = AppProperties.Limits(aiPerDevicePerDay = 2, aiPerIpPerDay = 3, aiGlobalPerDay = 4))
    private val service = AiService(ai, props)
    private val show = ShowInfo(showId = 1, name = "Silo", summary = "Um silo.", genres = listOf("Drama"), language = "pt")

    @Test
    fun `segunda pergunta igual vem do cache e nao chama a IA`() {
        every { ai.insight(any()) } returns Insight(Verdict.yes, "Vale sim.")

        val first = service.insight(show, "device-a", "1.1.1.1")
        val second = service.insight(show, "device-b", "2.2.2.2")

        assertFalse(first.cached)
        assertTrue(second.cached)
        assertEquals(Verdict.yes, second.verdict)
        verify(exactly = 1) { ai.insight(any()) }
    }

    @Test
    fun `cache separa idioma`() {
        every { ai.insight(any()) } answers { Insight(Verdict.maybe, firstArg<ShowInfo>().language) }
        service.insight(show, "device-a", "ip")
        val en = service.insight(show.copy(language = "en"), "device-a", "ip")
        assertEquals("en", en.text)
        assertFalse(en.cached)
    }

    @Test
    fun `estourar o limite do aparelho da 429`() {
        every { ai.insight(any()) } returns Insight(Verdict.yes, "ok")
        service.insight(show.copy(showId = 1), "device-a", "ip")
        service.insight(show.copy(showId = 2), "device-a", "ip")

        val e = assertThrows<ApiException> { service.insight(show.copy(showId = 3), "device-a", "ip") }
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, e.status)
    }

    @Test
    fun `falha da IA vira 503 e nao gasta o limite`() {
        every { ai.insight(any()) } throws AiUnavailableException("fora do ar")
        repeat(5) {
            val e = assertThrows<ApiException> { service.insight(show, "device-a", "ip") }
            assertEquals(HttpStatus.SERVICE_UNAVAILABLE, e.status)
        }
        assertEquals(2, service.perDevice.remaining("device-a"))
    }
}
