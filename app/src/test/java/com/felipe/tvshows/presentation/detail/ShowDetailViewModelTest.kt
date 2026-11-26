package com.felipe.tvshows.presentation.detail

import com.felipe.tvshows.domain.model.CastMember
import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.domain.model.ShowExtras
import com.felipe.tvshows.domain.repository.ShowRepository
import com.felipe.tvshows.domain.usecase.GetShowExtrasUseCase
import com.felipe.tvshows.domain.usecase.GetShowUseCase
import com.felipe.tvshows.domain.usecase.GetSimilarShowsUseCase
import com.felipe.tvshows.testutil.MainDispatcherRule
import com.felipe.tvshows.testutil.show
import io.mockk.coEvery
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

    private fun viewModel(id: Int = 1) = ShowDetailViewModel(
        id,
        GetShowUseCase(showRepository),
        GetShowExtrasUseCase(showRepository),
        GetSimilarShowsUseCase(showRepository),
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
        val drama = show(2, "Dark", genres = listOf("Drama"))
        coEvery { showRepository.getShow(1) } returns current
        coEvery { showRepository.cachedShows() } returns listOf(current, drama, show(3, "Comedy", genres = listOf("Comedy")))

        assertEquals(listOf(drama), viewModel().similar.value)
    }
}
