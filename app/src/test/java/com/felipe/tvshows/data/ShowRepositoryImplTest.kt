package com.felipe.tvshows.data

import com.felipe.tvshows.data.remote.TvMazeApi
import com.felipe.tvshows.data.repository.ShowRepositoryImpl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Teste de integração leve: Retrofit + JSON de verdade contra um servidor HTTP falso local
 * (MockWebServer). Garante que os DTOs leem o formato real do TVmaze.
 */
class ShowRepositoryImplTest {

    private lateinit var server: MockWebServer
    private lateinit var repository: ShowRepositoryImpl
    private lateinit var api: TvMazeApi

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TvMazeApi::class.java)
        // Dispatcher real de IO: aqui há uma chamada HTTP de verdade (para o servidor local).
        repository = ShowRepositoryImpl(api, Dispatchers.IO, rateLimitBackoffMs = 1)
    }

    @After
    fun tearDown() = server.shutdown()

    @Test
    fun `busca, converte e chama a url certa`() = runTest {
        server.enqueue(MockResponse().setBody(SEARCH_JSON))

        val shows = repository.searchShows("postman")

        assertEquals("/search/shows?q=postman", server.takeRequest().path)
        assertEquals(listOf("Postman Pat", "Sem Imagem"), shows.map { it.name })
        assertNull(shows[1].imageUrl)
        assertNull(shows[1].summaryHtml)
    }

    @Test
    fun `detalhe vem da memoria sem nova chamada`() = runTest {
        server.enqueue(MockResponse().setBody(SEARCH_JSON))
        repository.searchShows("postman")

        val show = repository.getShow(9551)

        assertEquals("Postman Pat", show.name)
        assertEquals(1, server.requestCount) // só a busca, nenhuma chamada extra
    }

    @Test(expected = HttpException::class)
    fun `erro 500 sobe como HttpException`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        repository.searchShows("postman")
    }

    @Test
    fun `HTTP 429 na agenda espera e tenta de novo`() = runTest {
        // 1 dia = 2 chamadas (TV e streaming). A primeira que chegar leva 429 e é repetida.
        val oneDay = ShowRepositoryImpl(api, Dispatchers.IO, daysBack = 1, rateLimitBackoffMs = 1)
        server.enqueue(MockResponse().setResponseCode(429))
        server.enqueue(MockResponse().setBody("[]"))
        server.enqueue(MockResponse().setBody("[]"))

        oneDay.getAiringThisWeek()

        assertEquals(3, server.requestCount)
    }

    @Test
    fun `favoritas vem embutidas, sem chamada de rede`() = runTest {
        val shows = repository.getFavorites()

        assertEquals(listOf("Silo", "Severance", "Ted Lasso", "Nocturne", "Dark"), shows.map { it.name })
        assertEquals(0, server.requestCount)
    }

    private companion object {
        val SEARCH_JSON = """
            [
              {"score":0.9,"show":{"id":9551,"name":"Postman Pat","url":"https://www.tvmaze.com/shows/9551/postman-pat",
                "summary":"<p><b>Postman Pat</b> delivers.</p>","image":{"medium":"https://img/m.jpg","original":"https://img/o.jpg"},
                "genres":["Children"],"premiered":"1981-09-16","language":"English","rating":{"average":null},
                "network":{"id":1,"name":"CBeebies","country":{"name":"UK"}},"webChannel":null,"extraField":"ignorado"}},
              {"score":0.5,"show":{"id":2,"name":"Sem Imagem","image":null,"summary":null,"genres":[]}}
            ]
        """.trimIndent()
    }
}
