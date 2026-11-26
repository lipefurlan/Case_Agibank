package com.felipe.tvshows.data

import com.felipe.tvshows.data.backend.BackendApi
import com.felipe.tvshows.data.backend.InsightRepositoryImpl
import com.felipe.tvshows.data.backend.ReviewRepositoryImpl
import com.felipe.tvshows.domain.model.Verdict
import com.felipe.tvshows.domain.repository.AiUnavailableException
import com.felipe.tvshows.domain.repository.RateLimitedException
import com.felipe.tvshows.testutil.show
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/** Cliente do backend contra um servidor falso: corpo enviado, parse da resposta e códigos de erro. */
class BackendRepositoriesTest {

    private lateinit var server: MockWebServer
    private lateinit var api: BackendApi

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(BackendApi::class.java)
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `insight manda o summary sem HTML e le o veredito`() = runTest {
        server.enqueue(MockResponse().setBody("""{"text":"Vale.","verdict":"maybe","cached":false}"""))

        val insight = withContext(Dispatchers.IO) { InsightRepositoryImpl(api, isEnabled = true).getInsight(show(1), "pt") }

        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("\"summary\":\"Postman Pat delivers.\""))
        assertTrue(body.contains("\"show_id\":1"))
        assertEquals(Verdict.MAYBE, insight.verdict)
    }

    @Test(expected = RateLimitedException::class)
    fun `429 vira RateLimitedException`() = runTest {
        server.enqueue(MockResponse().setResponseCode(429).setBody("""{"detail":"limit"}"""))
        withContext(Dispatchers.IO) { InsightRepositoryImpl(api, isEnabled = true).getInsight(show(1), "pt") }
    }

    @Test(expected = AiUnavailableException::class)
    fun `503 vira AiUnavailableException`() = runTest {
        server.enqueue(MockResponse().setResponseCode(503).setBody("""{"detail":"down"}"""))
        withContext(Dispatchers.IO) { InsightRepositoryImpl(api, isEnabled = true).getInsight(show(1), "pt") }
    }

    @Test
    fun `reviews leem media, contagem e a review do aparelho`() = runTest {
        server.enqueue(
            MockResponse().setBody(
                """{"average":4.5,"count":2,"reviews":[
                    {"rating":5,"text":"Top","created_at":"2026-11-25T10:00:00Z","mine":true},
                    {"rating":4,"text":null,"created_at":"2026-11-24T10:00:00Z","mine":false}]}""",
            ),
        )

        val summary = withContext(Dispatchers.IO) { ReviewRepositoryImpl(api, isEnabled = true).getReviews(9) }

        assertEquals("/shows/9/reviews", server.takeRequest().path)
        assertEquals(2, summary.count)
        assertEquals(5, summary.mine?.rating)
    }
}
