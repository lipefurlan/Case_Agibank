package com.felipe.tvshows.screenshots

import android.app.Application
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import org.robolectric.RuntimeEnvironment
import coil.Coil
import coil.ImageLoader
import coil.annotation.ExperimentalCoilApi
import coil.test.FakeImageLoaderEngine
import com.felipe.tvshows.data.mapper.toDomain
import com.felipe.tvshows.data.mapper.toExtras
import com.felipe.tvshows.data.remote.TvMazeApi
import com.felipe.tvshows.domain.model.CastMember
import com.felipe.tvshows.domain.model.Insight
import com.felipe.tvshows.domain.model.Review
import com.felipe.tvshows.domain.model.ReviewSummary
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.model.ShowExtras
import com.felipe.tvshows.domain.model.Verdict
import com.felipe.tvshows.domain.usecase.GetFavoriteShowsUseCase
import com.felipe.tvshows.presentation.detail.CastSection
import com.felipe.tvshows.presentation.detail.DetailActions
import com.felipe.tvshows.presentation.detail.ExtrasUiState
import com.felipe.tvshows.presentation.detail.InsightSection
import com.felipe.tvshows.presentation.detail.InsightUiState
import com.felipe.tvshows.presentation.detail.ReviewsSection
import com.felipe.tvshows.presentation.detail.ReviewsUiState
import com.felipe.tvshows.presentation.detail.ShowDetailScreen
import com.felipe.tvshows.presentation.detail.SimilarSection
import com.felipe.tvshows.presentation.list.ShowListScreen
import com.felipe.tvshows.presentation.list.ShowListUiState
import com.felipe.tvshows.presentation.theme.SeriesTheme
import com.felipe.tvshows.util.HtmlSummary
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLooper
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

/**
 * Gera prints das telas com dados reais do TVmaze (só roda com SCREENSHOTS=true, porque usa internet).
 * Não faz parte da entrega: serve para ver o visual sem um aparelho Android.
 */
@OptIn(ExperimentalCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR-w400dp-h880dp-xxhdpi")
class AppScreenshotsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val http = OkHttpClient()
    private val api = Retrofit.Builder()
        .baseUrl("https://api.tvmaze.com/")
        .client(http)
        .addConverterFactory(Json { ignoreUnknownKeys = true; explicitNulls = false }.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(TvMazeApi::class.java)

    private lateinit var shows: List<Show>
    private lateinit var favorites: List<Show>
    private lateinit var airing: List<Show>

    @Before
    fun setUp() {
        assumeTrue(System.getProperty("screenshots.enabled") == "true")
        runBlocking {
            shows = api.searchShows("postman").map { it.show.toDomain() }
            airing = com.felipe.tvshows.data.repository.lastDays(7).flatMap { d -> api.getSchedule("US", d) + api.getWebSchedule(d) }.mapNotNull { it.anyShow?.toDomain() }
                .filter { it.imageUrl != null }.distinctBy { it.id }.sortedWith(compareByDescending<Show> { it.popularity ?: 0 }.thenByDescending { it.rating ?: 0.0 })
            favorites = GetFavoriteShowsUseCase.FAVORITES.mapNotNull { runCatching { api.singleSearch(it).toDomain() }.getOrNull() }
        }
    }

    private fun installImages(urls: List<String?>) {
        val ctx = RuntimeEnvironment.getApplication()
        val engine = FakeImageLoaderEngine.Builder().apply {
            urls.filterNotNull().distinct().forEach { url ->
                runCatching {
                    val bytes = http.newCall(Request.Builder().url(url).build()).execute().use { it.body!!.bytes() }
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    intercept(url, BitmapDrawable(ctx.resources, bmp))
                }
            }
        }.build()
        Coil.setImageLoader(ImageLoader.Builder(ctx).components { add(engine) }.build())
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent(content)
        repeat(30) {
            composeRule.mainClock.advanceTimeBy(200)
            ShadowLooper.idleMainLooper()
        }
        composeRule.onRoot().captureRoboImage("build/screenshots/$name.png")
    }

    @Test fun lista_claro() = list("01-lista-claro", dark = false)
    @Test fun lista_escuro() = list("02-lista-escuro", dark = true)

    @Test @Config(qualifiers = "+h3600dp") fun lista_longa() = list("06-lista-longa", dark = false)

    private fun list(name: String, dark: Boolean) {
        val trending = airing.take(10)
        val recommended = com.felipe.tvshows.domain.usecase.RecommendShowsUseCase()(shows, airing + favorites)
        installImages((shows + favorites + trending + recommended).map { it.imageUrl })
        shoot(name) {
            SeriesTheme(darkTheme = dark) {
                ShowListScreen(
                    ShowListUiState.Success(shows), favorites, "postman", onRetry = {}, onOpenShow = { _, _ -> },
                    trending = trending, recommended = recommended,
                )
            }
        }
    }

    @Test fun lista_carregando() = shoot("07-carregando") {
        SeriesTheme(darkTheme = false) {
            ShowListScreen(ShowListUiState.Loading, emptyList(), "postman", {}, { _, _ -> })
        }
    }

    @Test fun lista_vazia() = shoot("08-vazio") {
        SeriesTheme(darkTheme = false) {
            ShowListScreen(ShowListUiState.Empty, emptyList(), "xyzabc", {}, { _, _ -> })
        }
    }

    @Test fun lista_erro() = shoot("05-erro-sem-internet") {
        SeriesTheme(darkTheme = false) {
            ShowListScreen(ShowListUiState.Error(com.felipe.tvshows.domain.model.ErrorKind.NETWORK), emptyList(), "postman", {}, { _, _ -> })
        }
    }

    @Test @Config(qualifiers = "pt-rBR-w400dp-h2600dp-xxhdpi")
    fun detalhe_claro() = detail("03-detalhe-claro", dark = false)

    @Test @Config(qualifiers = "pt-rBR-w400dp-h2600dp-xxhdpi")
    fun detalhe_escuro() = detail("04-detalhe-escuro", dark = true)

    private fun detail(name: String, dark: Boolean) {
        val show = favorites.firstOrNull { it.name == "Severance" } ?: shows.first()
        val extras = runBlocking { runCatching { api.getShowWithEmbeds(show.id).toExtras() }.getOrNull() }
            ?: ShowExtras(listOf(CastMember("—", null, null)), 0, 0)
        val similar = (favorites + shows).filter { it.id != show.id && it.genres.any { g -> g in show.genres } }.take(6)
        installImages(listOf(show.imageUrl) + extras.cast.map { it.imageUrl } + similar.map { it.imageUrl })
        // IA e reviews são exemplos fixos (o backend não roda aqui).
        val insight = Insight(
            "Vale sim, se você curte mistério de escritório com clima de ficção científica. O ritmo é lento no começo, mas cada episódio termina puxando o próximo.",
            Verdict.YES,
        )
        val reviews = ReviewSummary(
            average = 4.5,
            count = 2,
            reviews = listOf(
                Review(5, "Melhor série que vi no ano.", "2026-11-25T10:00:00Z", mine = true),
                Review(4, "Começa devagar, depois não dá pra parar.", "2026-11-24T10:00:00Z", mine = false),
            ),
        )
        shoot(name) {
            SeriesTheme(darkTheme = dark) {
                ShowDetailScreen(
                    show = show,
                    paragraphs = HtmlSummary.parse(show.summaryHtml),
                    startBounds = null,
                    actions = DetailActions({}, {}, {}, {}, { false }),
                    extras = { InsightSection(InsightUiState.Ready(insight), reviewCount = 2, onAsk = {}) },
                    belowSummary = {
                        CastSection(ExtrasUiState.Ready(extras))
                        ReviewsSection(ReviewsUiState.Ready(reviews), onSave = { _, _ -> }, onRetry = {})
                        SimilarSection(similar, onOpen = {})
                    },
                )
            }
        }
    }
}
