package com.felipe.tvshows.domain

import com.felipe.tvshows.domain.repository.ShowRepository
import com.felipe.tvshows.domain.usecase.GetSimilarShowsUseCase
import com.felipe.tvshows.testutil.show
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A regra de "parecidas" é de negócio, então ganha teste próprio, sem Android nenhum. */
class GetSimilarShowsUseCaseTest {

    private val repository: ShowRepository = mockk()
    private val useCase = GetSimilarShowsUseCase(repository)

    @Test
    fun `ordena por generos em comum e depois pela nota`() = runTest {
        val current = show(1, genres = listOf("Drama", "Mystery"))
        val twoGenres = show(2, "Dark", genres = listOf("Drama", "Mystery"))
        val oneGenreHigh = show(3, "Silo", genres = listOf("Drama"), rating = 8.5)
        val oneGenreLow = show(4, "Outra", genres = listOf("Mystery"), rating = 6.0)
        coEvery { repository.cachedShows() } returns listOf(oneGenreLow, current, oneGenreHigh, twoGenres)

        assertEquals(listOf(twoGenres, oneGenreHigh, oneGenreLow), useCase(current))
    }

    @Test
    fun `serie sem genero nao tem parecidas`() = runTest {
        assertTrue(useCase(show(1)).isEmpty())
    }

    @Test
    fun `respeita o limite`() = runTest {
        val current = show(1, genres = listOf("Drama"))
        coEvery { repository.cachedShows() } returns (2..20).map { show(it, "S$it", genres = listOf("Drama")) }

        assertEquals(3, useCase(current, limit = 3).size)
    }
}
