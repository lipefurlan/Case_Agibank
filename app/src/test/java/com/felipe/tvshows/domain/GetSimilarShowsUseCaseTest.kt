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
    fun `ordena por generos em comum, mesmo canal e depois popularidade`() = runTest {
        val current = show(1, genres = listOf("Drama", "Mystery"), channel = "Apple TV+")
        val sameChannel = show(2, "Silo", genres = listOf("Drama", "Mystery"), channel = "Apple TV+")
        val popular = show(3, "Outra", genres = listOf("Drama", "Mystery"), popularity = 99)
        val lessPopular = show(4, "Mais uma", genres = listOf("Mystery", "Drama"), popularity = 10)
        coEvery { repository.cachedShows() } returns listOf(lessPopular, current, popular, sameChannel)

        assertEquals(listOf(sameChannel, popular, lessPopular), useCase(current))
    }

    @Test
    fun `serie com 2 generos exige 2 em comum`() = runTest {
        val current = show(1, genres = listOf("Action", "Horror"))
        val onlyAction = show(2, "Ms. Marvel", genres = listOf("Action", "Comedy"))
        val both = show(3, "The Walking Dead", genres = listOf("Action", "Horror", "Drama"))
        coEvery { repository.cachedShows() } returns listOf(onlyAction, both)

        assertEquals(listOf(both), useCase(current))
    }

    @Test
    fun `nao mistura idiomas`() = runTest {
        val current = show(1, genres = listOf("Science-Fiction"), language = "English")
        val dark = show(2, "Dark", genres = listOf("Science-Fiction"), language = "German")
        val english = show(3, "Silo", genres = listOf("Science-Fiction"), language = "English")
        coEvery { repository.cachedShows() } returns listOf(dark, english)

        assertEquals(listOf(english), useCase(current))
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
