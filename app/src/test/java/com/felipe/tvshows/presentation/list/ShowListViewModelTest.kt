package com.felipe.tvshows.presentation.list

import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.domain.repository.ShowRepository
import com.felipe.tvshows.domain.usecase.GetFavoriteShowsUseCase
import com.felipe.tvshows.domain.usecase.SearchShowsUseCase
import com.felipe.tvshows.testutil.MainDispatcherRule
import com.felipe.tvshows.testutil.show
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import okhttp3.ResponseBody.Companion.toResponseBody
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

/**
 * Testes do ViewModel da lista com MockK (o "Mockito do Kotlin").
 * `coEvery` = "quando chamar esta função suspend, responda X" (como when().thenReturn()).
 * `coVerify` = "confira que foi chamada N vezes" (como verify()).
 */
class ShowListViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository: ShowRepository = mockk {
        coEvery { getFavorites(any()) } returns emptyList()
    }

    @Test
    fun `sucesso emite a lista`() = runTest {
        val shows = listOf(show(1), show(2, "Lastman"))
        coEvery { repository.searchShows("postman") } returns shows

        val viewModel = ShowListViewModel(SearchShowsUseCase(repository), GetFavoriteShowsUseCase(repository))

        assertEquals(ShowListUiState.Success(shows), viewModel.uiState.value)
    }

    @Test
    fun `lista vazia emite Empty`() = runTest {
        coEvery { repository.searchShows(any()) } returns emptyList()

        val viewModel = ShowListViewModel(SearchShowsUseCase(repository), GetFavoriteShowsUseCase(repository))

        assertEquals(ShowListUiState.Empty, viewModel.uiState.value)
    }

    @Test
    fun `sem internet emite Error de rede`() = runTest {
        coEvery { repository.searchShows(any()) } throws IOException("Unable to resolve host")

        val viewModel = ShowListViewModel(SearchShowsUseCase(repository), GetFavoriteShowsUseCase(repository))

        assertEquals(ShowListUiState.Error(ErrorKind.NETWORK), viewModel.uiState.value)
    }

    @Test
    fun `erro HTTP emite Error de servidor`() = runTest {
        coEvery { repository.searchShows(any()) } throws HttpException(
            Response.error<Any>(500, "".toResponseBody(null)),
        )

        val viewModel = ShowListViewModel(SearchShowsUseCase(repository), GetFavoriteShowsUseCase(repository))

        assertEquals(ShowListUiState.Error(ErrorKind.SERVER), viewModel.uiState.value)
    }

    @Test
    fun `tentar novamente depois do erro carrega a lista`() = runTest {
        val shows = listOf(show())
        coEvery { repository.searchShows(any()) } throws IOException() andThen shows

        val viewModel = ShowListViewModel(SearchShowsUseCase(repository), GetFavoriteShowsUseCase(repository))
        viewModel.retry()

        assertEquals(ShowListUiState.Success(shows), viewModel.uiState.value)
        coVerify(exactly = 2) { repository.searchShows("postman") }
    }

    @Test
    fun `ler o estado varias vezes nao refaz a chamada (simula rotacao)`() = runTest {
        coEvery { repository.searchShows(any()) } returns listOf(show())

        val viewModel = ShowListViewModel(SearchShowsUseCase(repository), GetFavoriteShowsUseCase(repository))
        // Na rotação a tela nova só volta a ler o StateFlow do mesmo ViewModel.
        repeat(3) { viewModel.uiState.value }

        coVerify(exactly = 1) { repository.searchShows(any()) }
    }

    @Test
    fun `favoritas falhando nao afetam a lista`() = runTest {
        coEvery { repository.searchShows(any()) } returns listOf(show())
        coEvery { repository.getFavorites(any()) } throws IOException()

        val viewModel = ShowListViewModel(SearchShowsUseCase(repository), GetFavoriteShowsUseCase(repository))

        assertEquals(emptyList<Any>(), viewModel.favorites.value)
        assertEquals(ShowListUiState.Success(listOf(show())), viewModel.uiState.value)
    }
}
