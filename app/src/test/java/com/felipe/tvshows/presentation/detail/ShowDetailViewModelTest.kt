package com.felipe.tvshows.presentation.detail

import com.felipe.tvshows.domain.model.CastMember
import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.domain.model.Insight
import com.felipe.tvshows.domain.model.ReviewSummary
import com.felipe.tvshows.domain.model.ShowExtras
import com.felipe.tvshows.domain.model.Verdict
import com.felipe.tvshows.domain.repository.AiUnavailableException
import com.felipe.tvshows.domain.repository.InsightRepository
import com.felipe.tvshows.domain.repository.RateLimitedException
import com.felipe.tvshows.domain.repository.ReviewRepository
import com.felipe.tvshows.domain.repository.ShowRepository
import com.felipe.tvshows.domain.usecase.GetShowExtrasUseCase
import com.felipe.tvshows.domain.usecase.GetShowUseCase
import com.felipe.tvshows.domain.usecase.GetSimilarShowsUseCase
import com.felipe.tvshows.testutil.MainDispatcherRule
import com.felipe.tvshows.testutil.show
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ShowDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val showRepository: ShowRepository = mockk()
    private val insightRepository: InsightRepository = mockk { every { isEnabled } returns false }
    private val reviewRepository: ReviewRepository = mockk { every { isEnabled } returns false }

    private fun viewModel(id: Int = 1) = ShowDetailViewModel(
        id,
        GetShowUseCase(showRepository),
        GetShowExtrasUseCase(showRepository),
        GetSimilarShowsUseCase(showRepository),
        insightRepository,
        reviewRepository,
    )

    @Before
    fun setUp() {
        // Extras (elenco e parecidas) por padrão vazios; cada teste muda o que precisa.
        coEvery { showRepository.getShowExtras(any()) } returns ShowExtras(emptyList(), 0, 0)
        coEvery { showRepository.cachedShows() } returns emptyList()
    }

    @Test
    fun `carrega a serie e converte o summary`() = runTest {
        coEvery { showRepository.getShow(1) } returns show(1)

        val state = viewModel().uiState.value

        assertTrue(state is ShowDetailUiState.Success)
        state as ShowDetailUiState.Success
        assertEquals("Postman Pat", state.show.name)
        assertEquals("Postman Pat delivers.", state.paragraphs.single().plainText)
    }

    @Test
    fun `summary nulo vira lista vazia de paragrafos`() = runTest {
        coEvery { showRepository.getShow(1) } returns show(1, summary = null)

        val state = viewModel().uiState.value as ShowDetailUiState.Success

        assertTrue(state.paragraphs.isEmpty())
    }

    @Test
    fun `erro ao buscar a serie emite Error`() = runTest {
        coEvery { showRepository.getShow(any()) } throws IOException()

        assertEquals(ShowDetailUiState.Error(ErrorKind.NETWORK), viewModel().uiState.value)
    }

    @Test
    fun `retry depois do erro mostra a serie`() = runTest {
        coEvery { showRepository.getShow(1) } throws IOException() andThen show(1)

        val vm = viewModel()
        vm.retry()

        assertTrue(vm.uiState.value is ShowDetailUiState.Success)
    }

    @Test
    fun `elenco e episodios chegam no estado de extras`() = runTest {
        val extras = ShowExtras(listOf(CastMember("Ken Barrie", "Pat", null)), episodeCount = 12, seasonCount = 2)
        coEvery { showRepository.getShow(1) } returns show(1)
        coEvery { showRepository.getShowExtras(1) } returns extras

        assertEquals(ExtrasUiState.Ready(extras), viewModel().extras.value)
    }

    @Test
    fun `falha nos extras esconde a secao e mantem o detalhe`() = runTest {
        coEvery { showRepository.getShow(1) } returns show(1)
        coEvery { showRepository.getShowExtras(1) } throws IOException()

        val vm = viewModel()

        assertEquals(ExtrasUiState.Hidden, vm.extras.value)
        assertTrue(vm.uiState.value is ShowDetailUiState.Success)
    }

    @Test
    fun `parecidas vem das series em memoria com genero em comum`() = runTest {
        val current = show(1, genres = listOf("Drama", "Children"))
        val drama = show(2, "Dark", genres = listOf("Children", "Drama"))
        coEvery { showRepository.getShow(1) } returns current
        coEvery { showRepository.cachedShows() } returns listOf(current, drama, show(3, "Comedy", genres = listOf("Comedy")))

        assertEquals(listOf(drama), viewModel().similar.value)
    }

    @Test
    fun `sem backend a IA e as reviews ficam escondidas`() = runTest {
        coEvery { showRepository.getShow(1) } returns show(1)

        val vm = viewModel()

        assertEquals(InsightUiState.Hidden, vm.insight.value)
        assertEquals(ReviewsUiState.Hidden, vm.reviews.value)
        coVerify(exactly = 0) { reviewRepository.getReviews(any()) }
    }

    @Test
    fun `IA responde com veredito e o estado vira Ready`() = runTest {
        val insight = Insight("Vale, é uma série leve.", Verdict.YES)
        every { insightRepository.isEnabled } returns true
        coEvery { showRepository.getShow(1) } returns show(1)
        coEvery { insightRepository.getInsight(any(), "pt") } returns insight

        val vm = viewModel()
        vm.askInsight("pt")

        assertEquals(InsightUiState.Ready(insight), vm.insight.value)
    }

    @Test
    fun `limite da IA vira Error LIMIT e o detalhe continua`() = runTest {
        every { insightRepository.isEnabled } returns true
        coEvery { showRepository.getShow(1) } returns show(1)
        coEvery { insightRepository.getInsight(any(), any()) } throws RateLimitedException()

        val vm = viewModel()
        vm.askInsight("en")

        assertEquals(InsightUiState.Error(InsightFailure.LIMIT), vm.insight.value)
        assertTrue(vm.uiState.value is ShowDetailUiState.Success)
    }

    @Test
    fun `IA fora do ar vira Error UNAVAILABLE`() = runTest {
        every { insightRepository.isEnabled } returns true
        coEvery { showRepository.getShow(1) } returns show(1)
        coEvery { insightRepository.getInsight(any(), any()) } throws AiUnavailableException()

        val vm = viewModel()
        vm.askInsight("pt")

        assertEquals(InsightUiState.Error(InsightFailure.UNAVAILABLE), vm.insight.value)
    }

    @Test
    fun `publicar review atualiza a lista`() = runTest {
        val empty = ReviewSummary(average = null, count = 0, reviews = emptyList())
        val after = ReviewSummary(average = 5.0, count = 1, reviews = emptyList())
        every { reviewRepository.isEnabled } returns true
        coEvery { showRepository.getShow(1) } returns show(1)
        coEvery { reviewRepository.getReviews(1) } returns empty
        coEvery { reviewRepository.saveReview(1, 5, "Ótima") } returns after

        val vm = viewModel()
        vm.saveReview(5, "Ótima")

        assertEquals(ReviewsUiState.Ready(after), vm.reviews.value)
    }

    @Test
    fun `falha ao publicar mantem as reviews e avisa`() = runTest {
        val summary = ReviewSummary(average = 4.0, count = 1, reviews = emptyList())
        every { reviewRepository.isEnabled } returns true
        coEvery { showRepository.getShow(1) } returns show(1)
        coEvery { reviewRepository.getReviews(1) } returns summary
        coEvery { reviewRepository.saveReview(any(), any(), any()) } throws IOException()

        val vm = viewModel()
        vm.saveReview(3, null)

        assertEquals(ReviewsUiState.Ready(summary, sending = false, sendFailed = true), vm.reviews.value)
    }
}
