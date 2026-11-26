package com.felipe.tvshows.presentation.detail

import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.domain.repository.ShowRepository
import com.felipe.tvshows.domain.usecase.GetShowUseCase
import com.felipe.tvshows.testutil.MainDispatcherRule
import com.felipe.tvshows.testutil.show
import io.mockk.coEvery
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

    private fun viewModel(id: Int = 1) = ShowDetailViewModel(id, GetShowUseCase(showRepository))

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
}
