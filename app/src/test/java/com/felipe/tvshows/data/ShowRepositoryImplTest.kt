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

    @Before
    fun setUp() {
        server = MockWebServer().apply { start() }
        val api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(Json { ignoreUnknownKeys = true }.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TvMazeApi::class.java)
        // Dispatcher real de IO: aqui há uma chamada HTTP de verdade (para o servidor local).
        repository = ShowRepositoryImpl(api, Dispatchers.IO)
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

    @Test
    fun `detalhe fora da memoria busca na API`() = runTest {
        server.enqueue(MockResponse().setBody("""{"id":77,"name":"Dark","url":"https://www.tvmaze.com/shows/77/dark"}"""))

        val show = repository.getShow(77)

        assertEquals("/shows/77", server.takeRequest().path)
        assertEquals("Dark", show.name)
    }

    @Test
    fun `elenco e episodios usam o embed e ficam em memoria`() = runTest {
        server.enqueue(MockResponse().setBody(EMBED_JSON))

        val extras = repository.getShowExtras(9551)
        repository.getShowExtras(9551) // segunda vez: vem da memória

        assertEquals("/shows/9551?embed[]=cast&embed[]=episodes", server.takeRequest().path)
        assertEquals(1, server.requestCount)
        assertEquals(listOf("Ken Barrie"), extras.cast.map { it.name })
        assertEquals("Postman Pat", extras.cast.single().character)
        assertEquals(3, extras.episodeCount)
        assertEquals(2, extras.seasonCount)
    }

    @Test
    fun `agenda da semana junta TV e streaming, tira repetidas e ordena por popularidade`() = runTest {
        // O MockWebServer responde na ordem dos pedidos, mas os dois vão em paralelo:
        // o dispatcher escolhe a resposta pela URL.
        server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
            override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest) = when {
                request.path!!.startsWith("/schedule/web") -> MockResponse().setBody(WEB_SCHEDULE_JSON)
                request.path!!.startsWith("/schedule?country=US") -> MockResponse().setBody(TV_SCHEDULE_JSON)
                else -> MockResponse().setResponseCode(404)
            }
        }

        val shows = repository.getAiringThisWeek()
        repository.getAiringThisWeek() // segunda vez: vem da memória

        assertEquals(listOf("Severance", "Ted Lasso", "Jornal"), shows.map { it.name })
        assertEquals(98, shows.first().popularity)
        assertEquals(14, server.requestCount) // 7 dias x 2 agendas, e nada na segunda vez
    }

    @Test
    fun `agenda com uma das chamadas falhando usa a outra`() = runTest {
        server.dispatcher = object : okhttp3.mockwebserver.Dispatcher() {
            override fun dispatch(request: okhttp3.mockwebserver.RecordedRequest) =
                if (request.path!!.startsWith("/schedule/web")) MockResponse().setBody(WEB_SCHEDULE_JSON)
                else MockResponse().setResponseCode(500)
        }

        assertEquals(listOf("Severance", "Ted Lasso"), repository.getAiringThisWeek().map { it.name })
    }

    @Test
    fun `ultimos dias no formato do TVmaze, virando o mes`() {
        val now = java.util.Calendar.getInstance().apply { set(2026, java.util.Calendar.DECEMBER, 2) }

        assertEquals(listOf("2026-12-02", "2026-12-01", "2026-11-30"), com.felipe.tvshows.data.repository.lastDays(3, now))
    }

    @Test(expected = HttpException::class)
    fun `erro 500 sobe como HttpException`() = runTest {
        server.enqueue(MockResponse().setResponseCode(500))
        repository.searchShows("postman")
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

        // Agenda de TV: a série vem em "show". "Sem Pôster" fica de fora; "Jornal" aparece 2x.
        val TV_SCHEDULE_JSON = """
            [
              {"id":1,"name":"Ep 1","show":{"id":10,"name":"Jornal","weight":40,"image":{"medium":"https://img/j.jpg"}}},
              {"id":2,"name":"Ep 2","show":{"id":10,"name":"Jornal","weight":40,"image":{"medium":"https://img/j.jpg"}}},
              {"id":3,"name":"Ep 1","show":{"id":11,"name":"Sem Pôster","weight":99,"image":null}}
            ]
        """.trimIndent()

        // Agenda de streaming: a série vem em "_embedded.show".
        val WEB_SCHEDULE_JSON = """
            [
              {"id":4,"name":"Ep 1","_embedded":{"show":{"id":20,"name":"Ted Lasso","weight":90,"image":{"medium":"https://img/t.jpg"}}}},
              {"id":5,"name":"Ep 1","_embedded":{"show":{"id":21,"name":"Severance","weight":98,"image":{"medium":"https://img/s.jpg"}}}}
            ]
        """.trimIndent()

        val EMBED_JSON = """
            {"id":9551,"name":"Postman Pat","_embedded":{
              "cast":[{"person":{"id":1,"name":"Ken Barrie","image":{"medium":"http://img/ken.jpg"}},
                       "character":{"id":2,"name":"Postman Pat","image":null}}],
              "episodes":[{"id":1,"season":1,"number":1},{"id":2,"season":1,"number":2},{"id":3,"season":2,"number":1}]}}
        """.trimIndent()
    }
}
