package br.com.agibankcase.backend

import br.com.agibankcase.backend.review.ReviewRepository
import br.com.agibankcase.backend.review.ReviewService
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.delete
import org.springframework.test.web.servlet.get
import org.springframework.test.web.servlet.post

/**
 * Teste de integração: sobe o Spring inteiro com H2 (modo Postgres) e as migrações do Flyway,
 * e chama a API pelo MockMvc (como o @SpringBootTest + MockMvc que você já conhece).
 */
@SpringBootTest(properties = ["app.limits.review-writes-per-minute=5"])
@AutoConfigureMockMvc
class ReviewApiTest(
    @Autowired val mvc: MockMvc,
    @Autowired val repository: ReviewRepository,
    @Autowired val service: ReviewService,
) {
    private val url = "/shows/1/reviews"
    private val a = "11111111-1111-1111-1111-111111111111"
    private val b = "22222222-2222-2222-2222-222222222222"

    @BeforeEach
    fun clean() {
        repository.deleteAll()
        service.writeLimiter.reset()
    }

    private fun postReview(device: String, json: String, path: String = url) =
        mvc.post(path) {
            header("X-Device-Id", device)
            contentType = MediaType.APPLICATION_JSON
            content = json
        }

    @Test
    fun `health responde`() {
        mvc.get("/health").andExpect { status { isOk() }; jsonPath("$.status") { value("UP") } }
    }

    @Test
    fun `lista vazia`() {
        mvc.get(url) { header("X-Device-Id", a) }.andExpect {
            status { isOk() }
            jsonPath("$.average") { value(null) }
            jsonPath("$.count") { value(0) }
            jsonPath("$.reviews.length()") { value(0) }
        }
    }

    @Test
    fun `exige X-Device-Id valido`() {
        mvc.get(url).andExpect { status { isBadRequest() }; jsonPath("$.detail") { exists() } }
        postReview("x", """{"rating":5}""").andExpect { status { isBadRequest() } }
    }

    @Test
    fun `cria reviews e calcula a media`() {
        postReview(a, """{"rating":5,"text":"Ótima"}""").andExpect { status { isOk() } }
        postReview(b, """{"rating":2,"text":null}""").andExpect {
            status { isOk() }
            jsonPath("$.count") { value(2) }
            jsonPath("$.average") { value(3.5) }
            jsonPath("$.reviews[0].rating") { value(2) }
            jsonPath("$.reviews[0].mine") { value(true) }
            jsonPath("$.reviews[0].created_at") { exists() }
            jsonPath("$.reviews[1].mine") { value(false) }
        }
    }

    @Test
    fun `upsert mantem 1 review por aparelho`() {
        postReview(a, """{"rating":1,"text":"ruim"}""")
        postReview(a, """{"rating":5,"text":"  mudei de ideia  "}""").andExpect {
            jsonPath("$.count") { value(1) }
            jsonPath("$.reviews[0].rating") { value(5) }
            jsonPath("$.reviews[0].text") { value("mudei de ideia") }
        }
    }

    @Test
    fun `reviews sao separadas por serie`() {
        postReview(a, """{"rating":5}""")
        mvc.get("/shows/2/reviews") { header("X-Device-Id", a) }.andExpect { jsonPath("$.count") { value(0) } }
    }

    @Test
    fun `valida a nota`() {
        postReview(a, """{"rating":0}""").andExpect { status { isUnprocessableEntity() } }
        postReview(a, """{"rating":6}""").andExpect { status { isUnprocessableEntity() } }
        postReview(a, """{"text":"sem nota"}""").andExpect { status { isUnprocessableEntity() } }
    }

    @Test
    fun `apaga a minha review`() {
        postReview(a, """{"rating":3}""")
        mvc.delete("$url/me") { header("X-Device-Id", a) }.andExpect { status { isNoContent() } }
        mvc.get(url) { header("X-Device-Id", a) }.andExpect { jsonPath("$.count") { value(0) } }
    }

    @Test
    fun `limita envios por minuto`() {
        repeat(5) { postReview(a, """{"rating":3}""").andExpect { status { isOk() } } }
        postReview(a, """{"rating":3}""").andExpect { status { isTooManyRequests() } }
    }
}
