package com.felipe.tvshows.presentation.list

import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.domain.repository.ShowRepository
import com.felipe.tvshows.domain.usecase.GetAiringThisWeekUseCase
import com.felipe.tvshows.domain.usecase.GetFavoriteShowsUseCase
import com.felipe.tvshows.domain.usecase.RecommendShowsUseCase
import com.felipe.tvshows.domain.usecase.SearchShowsUseCase
import com.felipe.tvshows.testutil.MainDispatcherRule
import com.felipe.tvshows.testutil.show
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/**
 * Testes do ViewModel da lista com MockK (o "Mockito do Kotlin").
 * `coEvery` = "quando chamar esta função suspend, responda X" (como when().thenReturn()).
 */
class ShowListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository: ShowRepository = mockk()

    private fun viewModel() = ShowListViewModel(
        SearchShowsUseCase(repository),
        GetFavoriteShowsUseCase(repository),
        GetAiringThisWeekUseCase(repository),
        RecommendShowsUseCase(),
    )

    @Before
    fun setUp() {
        // O leque de favoritas (easter egg) é um fluxo à parte; por padrão volta vazio.
        coEvery { repository.getFavorites(any()) } returns emptyList()
        // A agenda da semana (Top 10 e recomendados) também é à parte; por padrão vazia.
        coEvery { repository.getAiringThisWeek() } returns emptyList()
    }

    @Test
    fun `sucesso emite a lista`() = runTest {
        val shows = listOf(show(1), show(2, "Lastman"))
        coEvery { repository.searchShows("postman") } returns shows

        assertEquals(ShowListUiState.Success(shows), viewModel().uiState.value)
    }

    @Test
    fun `lista vazia emite Empty`() = runTest {
        coEvery { repository.searchShows(any()) } returns emptyList()

        assertEquals(ShowListUiState.Empty, viewModel().uiState.value)
    }

    @Test
    fun `sem internet emite Error de rede`() = runTest {
        coEvery { repository.searchShows(any()) } throws IOException("Unable to resolve host")

        assertEquals(ShowListUiState.Error(ErrorKind.NETWORK), viewModel().uiState.value)
    }

    @Test
    fun `ler o estado varias vezes nao refaz a chamada (simula rotacao)`() = runTest {
        coEvery { repository.searchShows(any()) } returns listOf(show())

        val viewModel = viewModel()
        // Na rotação a tela nova só volta a ler o StateFlow do mesmo ViewModel.
        repeat(3) { viewModel.uiState.value }

        coVerify(exactly = 1) { repository.searchShows(any()) }
    }
}
