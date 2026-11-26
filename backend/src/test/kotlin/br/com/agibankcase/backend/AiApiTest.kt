package br.com.agibankcase.backend

import br.com.agibankcase.backend.ai.AiClient
import br.com.agibankcase.backend.ai.AiService
import br.com.agibankcase.backend.ai.Insight
import br.com.agibankcase.backend.ai.SimilarShow
import br.com.agibankcase.backend.ai.Verdict
import com.ninjasquad.springmockk.MockkBean
import io.mockk.every
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.post

/** Endpoints de IA com o Claude trocado por um mock (@MockkBean = @MockBean do MockK). */
@SpringBootTest(
    properties = [
        "app.limits.ai-per-device-per-day=3",
        "app.limits.ai-per-ip-per-day=5",
        "app.limits.ai-global-per-day=8",
    ],
)
@AutoConfigureMockMvc
class AiApiTest(@Autowired val mvc: MockMvc, @Autowired val service: AiService) {

    @MockkBean
    lateinit var ai: AiClient

    private val device = "33333333-3333-3333-3333-333333333333"

    private fun show(id: Int = 42, language: String = "pt") =
        """{"show_id":$id,"name":"Postman Pat","summary":"Um carteiro e seu gato.","genres":["Children"],"language":"$language"}"""

    private fun ask(body: String, dev: String = device, ip: String = "200.0.0.1", path: String = "/ai/insight") =
        mvc.post(path) {
            header("X-Device-Id", dev)
            header("X-Real-IP", ip)
            contentType = MediaType.APPLICATION_JSON
            content = body
        }

    @BeforeEach
    fun setup() {
        service.resetForTests()
        every { ai.insight(any()) } returns Insight(Verdict.yes, "Vale sim.")
        every { ai.similar(any()) } returns (0 until 5).map { SimilarShow("Parecida $it", "mesmo clima") }
    }

    @Test
    fun `insight responde no contrato do app`() {
        ask(show()).andExpect {
            status { isOk() }
            jsonPath("$.text") { value("Vale sim.") }
            jsonPath("$.verdict") { value("yes") }
            jsonPath("$.cached") { value(false) }
        }
        ask(show(), dev = "44444444-4444-4444-4444-444444444444").andExpect { jsonPath("$.cached") { value(true) } }
    }

    @Test
    fun `limite diario por aparelho responde 429`() {
        (1..3).forEach { ask(show(it)).andExpect { status { isOk() } } }
        ask(show(99)).andExpect { status { isTooManyRequests() }; jsonPath("$.detail") { exists() } }
    }

    @Test
    fun `limite por IP vale mesmo trocando o device id`() {
        (1..5).forEach { ask(show(it), dev = "forjado-000$it").andExpect { status { isOk() } } }
        ask(show(99), dev = "forjado-9999").andExpect { status { isTooManyRequests() } }
    }

    @Test
    fun `teto global do servico`() {
        (1..8).forEach { ask(show(it), dev = "device-000$it", ip = "10.0.0.$it").andExpect { status { isOk() } } }
        ask(show(99), dev = "device-9999", ip = "10.0.0.99").andExpect { status { isTooManyRequests() } }
    }

    @Test
    fun `valida entrada`() {
        ask(show(language = "es")).andExpect { status { isUnprocessableEntity() } }
        val big = """{"show_id":1,"name":"X","summary":"${"x".repeat(3001)}","genres":[],"language":"pt"}"""
        ask(big).andExpect { status { isUnprocessableEntity() } }
        mvc.post("/ai/insight") { contentType = MediaType.APPLICATION_JSON; content = show() }
            .andExpect { status { isBadRequest() } }
    }

    @Test
    fun `series parecidas`() {
        ask(show(), path = "/ai/similar").andExpect {
            status { isOk() }
            jsonPath("$.suggestions.length()") { value(5) }
            jsonPath("$.suggestions[0].name") { value("Parecida 0") }
            jsonPath("$.cached") { value(false) }
        }
    }
}
