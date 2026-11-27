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
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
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
        // O leque de favoritas (easter egg) é um fluxo à parte; por padrão volta vazio.
        coEvery { repository.getFavorites(any()) } returns emptyList()
        // A agenda do dia (Top 10 e recomendados) também é à parte; por padrão vazia.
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
    fun `erro HTTP emite Error de servidor`() = runTest {
        coEvery { repository.searchShows(any()) } throws HttpException(
            Response.error<Any>(500, "".toResponseBody(null)),
        )

        assertEquals(ShowListUiState.Error(ErrorKind.SERVER), viewModel().uiState.value)
    }

    @Test
    fun `tentar novamente depois do erro carrega a lista`() = runTest {
        val shows = listOf(show())
        coEvery { repository.searchShows(any()) } throws IOException() andThen shows

        val viewModel = viewModel()
        viewModel.retry()

        assertEquals(ShowListUiState.Success(shows), viewModel.uiState.value)
        coVerify(exactly = 2) { repository.searchShows("postman") }
    }

    @Test
    fun `ler o estado varias vezes nao refaz a chamada (simula rotacao)`() = runTest {
        coEvery { repository.searchShows(any()) } returns listOf(show())

        val viewModel = viewModel()
        // Na rotação a tela nova só volta a ler o StateFlow do mesmo ViewModel.
        repeat(3) { viewModel.uiState.value }

        coVerify(exactly = 1) { repository.searchShows(any()) }
    }

    @Test
    fun `favoritas carregam no leque`() = runTest {
        coEvery { repository.searchShows(any()) } returns listOf(show())
        coEvery { repository.getFavorites(GetFavoriteShowsUseCase.FAVORITES) } returns listOf(show(7, "Silo"))

        assertEquals(listOf(show(7, "Silo")), viewModel().favorites.value)
    }

    @Test
    fun `favoritas falhando nao afetam a lista`() = runTest {
        coEvery { repository.searchShows(any()) } returns listOf(show())
        coEvery { repository.getFavorites(any()) } throws IOException()

        val viewModel = viewModel()

        assertEquals(emptyList<Any>(), viewModel.favorites.value)
        assertEquals(ShowListUiState.Success(listOf(show())), viewModel.uiState.value)
    }

    @Test
    fun `busca pelo nome espera o debounce e chama com o termo digitado`() = runTest {
        coEvery { repository.searchShows("postman") } returns listOf(show())
        coEvery { repository.searchShows("silo") } returns listOf(show(7, "Silo"))
        val viewModel = viewModel()

        viewModel.onQueryChange("si")
        viewModel.onQueryChange("silo")
        advanceTimeBy(ShowListViewModel.SEARCH_DEBOUNCE_MS - 1)
        coVerify(exactly = 0) { repository.searchShows("silo") } // ainda dentro do debounce
        advanceUntilIdle()

        assertEquals(ShowListUiState.Success(listOf(show(7, "Silo"))), viewModel.uiState.value)
        assertEquals("silo", viewModel.searchedTerm.value)
        coVerify(exactly = 0) { repository.searchShows("si") } // digitação rápida: só a última vale
    }

    @Test
    fun `apagar a busca volta para postman`() = runTest {
        coEvery { repository.searchShows(any()) } returns listOf(show())
        val viewModel = viewModel()

        viewModel.onQueryChange("dark")
        advanceUntilIdle()
        viewModel.onQueryChange("")
        advanceUntilIdle()

        assertEquals("postman", viewModel.searchedTerm.value)
        coVerify(exactly = 2) { repository.searchShows("postman") }
    }

    @Test
    fun `tecla buscar nao espera o debounce`() = runTest {
        coEvery { repository.searchShows(any()) } returns emptyList()
        val viewModel = viewModel()

        viewModel.onQueryChange("xyz")
        viewModel.searchNow()

        assertEquals(ShowListUiState.Empty, viewModel.uiState.value)
        coVerify(exactly = 1) { repository.searchShows("xyz") }
    }

    @Test
    fun `top 10 mostra as 10 primeiras da agenda do dia`() = runTest {
        coEvery { repository.searchShows(any()) } returns listOf(show())
        coEvery { repository.getAiringThisWeek() } returns (100..114).map { show(it, "S$it") }

        assertEquals((100..109).toList(), viewModel().trending.value.map { it.id })
    }

    @Test
    fun `recomendados completam a busca ate 20 com generos parecidos`() = runTest {
        val results = (1..8).map { show(it, "R$it", genres = listOf("Children")) }
        val pool = (100..130).map { show(it, "P$it", genres = listOf(if (it % 2 == 0) "Children" else "Horror")) }
        coEvery { repository.searchShows(any()) } returns results
        coEvery { repository.getAiringThisWeek() } returns pool

        val recommended = viewModel().recommended.value

        assertEquals(12, recommended.size) // 8 resultados + 12 recomendados = 20
        assertEquals(true, recommended.all { "Children" in it.genres })
    }

    @Test
    fun `agenda falhando so esconde top 10 e recomendados`() = runTest {
        coEvery { repository.searchShows(any()) } returns listOf(show())
        coEvery { repository.getAiringThisWeek() } throws IOException()

        val viewModel = viewModel()

        assertEquals(emptyList<Any>(), viewModel.trending.value)
        assertEquals(emptyList<Any>(), viewModel.recommended.value)
        assertEquals(ShowListUiState.Success(listOf(show())), viewModel.uiState.value)
    }
}
