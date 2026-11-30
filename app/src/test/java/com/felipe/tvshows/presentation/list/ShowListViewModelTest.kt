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
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import okhttp3.ResponseBody.Companion.toResponseBody
import retrofit2.HttpException
import retrofit2.Response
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
        // As favoritas (easter egg, embutidas no app) são um fluxo à parte; aqui voltam vazias.
        coEvery { repository.getFavorites() } returns emptyList()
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
    fun `ler o estado varias vezes nao refaz a chamada`() = runTest {
        coEvery { repository.searchShows(any()) } returns listOf(show())

        val viewModel = viewModel()
        // Na rotação o Fragment novo recebe o MESMO ViewModel (ViewModelStore) e só volta a ler
        // o StateFlow. Este teste cobre essa parte: ler o estado não dispara outra busca.
        // Ele não recria Fragment nem Activity; isso está no teste manual 2 do README.
        repeat(3) { viewModel.uiState.value }

        coVerify(exactly = 1) { repository.searchShows(any()) }
    }

    @Test
    fun `HTTP 429 emite Error de limite de chamadas`() = runTest {
        val tooMany = HttpException(Response.error<Any>(429, "".toResponseBody()))
        coEvery { repository.searchShows(any()) } throws tooMany

        assertEquals(ShowListUiState.Error(ErrorKind.RATE_LIMIT), viewModel().uiState.value)
    }

    @Test
    fun `abertura espera o Top 10 e mostra tudo de uma vez`() = runTest {
        coEvery { repository.searchShows(any()) } returns listOf(show())
        coEvery { repository.getAiringThisWeek() } coAnswers { delay(1_000); listOf(show(2, "Silo")) }

        val viewModel = viewModel()
        // A busca já voltou, mas a tela segura o Loading até o Top 10 chegar.
        assertEquals(ShowListUiState.Loading, viewModel.uiState.value)

        advanceTimeBy(1_001)
        assertEquals(ShowListUiState.Success(listOf(show())), viewModel.uiState.value)
        assertEquals(listOf("Silo"), viewModel.trending.value.map { it.name })
    }

    @Test
    fun `Top 10 lento nao prende a tela`() = runTest {
        coEvery { repository.searchShows(any()) } returns listOf(show())
        coEvery { repository.getAiringThisWeek() } coAnswers { delay(60_000); listOf(show(2, "Silo")) }

        val viewModel = viewModel()
        advanceTimeBy(ShowListViewModel.EXTRAS_WAIT_MS + 1)

        // Passou do limite: a busca aparece sozinha e o Top 10 entra quando chegar.
        assertEquals(ShowListUiState.Success(listOf(show())), viewModel.uiState.value)
        assertEquals(emptyList<String>(), viewModel.trending.value.map { it.name })
    }
}
