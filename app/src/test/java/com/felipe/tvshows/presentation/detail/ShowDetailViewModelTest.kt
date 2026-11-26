package com.felipe.tvshows.presentation.detail

import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.domain.repository.InsightRepository
import com.felipe.tvshows.domain.repository.RateLimitedException
import com.felipe.tvshows.domain.repository.ReviewRepository
import com.felipe.tvshows.domain.repository.ShowRepository
import com.felipe.tvshows.domain.usecase.GetShowUseCase
import com.felipe.tvshows.testutil.MainDispatcherRule
import com.felipe.tvshows.testutil.show
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ShowDetailViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val showRepository: ShowRepository = mockk()
    private val insightRepository: InsightRepository = mockk { every { isEnabled } returns false }
    private val reviewRepository: ReviewRepository = mockk { every { isEnabled } returns false }

    private fun viewModel(id: Int = 1) = ShowDetailViewModel(id, GetShowUseCase(showRepository), insightRepository, reviewRepository)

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
    fun `sem backend a IA e as reviews ficam escondidas`() = runTest {
        coEvery { showRepository.getShow(1) } returns show(1)

        val vm = viewModel()

        assertEquals(InsightUiState.Hidden, vm.insight.value)
        assertEquals(ReviewsUiState.Hidden, vm.reviews.value)
        coVerify(exactly = 0) { reviewRepository.getReviews(any()) }
    }

    @Test
    fun `IA responde e o estado vira Ready`() = runTest {
        every { insightRepository.isEnabled } returns true
        coEvery { showRepository.getShow(1) } returns show(1)
        coEvery { insightRepository.getInsight(any(), "pt") } returns "Vale, é uma série leve."

        val vm = viewModel()
        vm.askInsight("pt")

        assertEquals(InsightUiState.Ready("Vale, é uma série leve."), vm.insight.value)
    }

    @Test
    fun `limite da IA vira Error com limitReached`() = runTest {
        every { insightRepository.isEnabled } returns true
        coEvery { showRepository.getShow(1) } returns show(1)
        coEvery { insightRepository.getInsight(any(), any()) } throws RateLimitedException()

        val vm = viewModel()
        vm.askInsight("en")

        assertEquals(InsightUiState.Error(limitReached = true), vm.insight.value)
        // O detalhe continua de pé mesmo com a IA falhando.
        assertTrue(vm.uiState.value is ShowDetailUiState.Success)
    }
}
