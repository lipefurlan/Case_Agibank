package com.felipe.tvshows.domain

import com.felipe.tvshows.domain.usecase.RecommendShowsUseCase
import com.felipe.tvshows.testutil.show
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Função pura: entra a busca e as candidatas, sai a lista de recomendados. Sem mock nenhum. */
class RecommendShowsUseCaseTest {

    private val recommend = RecommendShowsUseCase()

    @Test
    fun `genero mais frequente na busca pesa mais e o empate vai pela popularidade`() {
        val results = listOf(
            show(1, genres = listOf("Children", "Comedy")),
            show(2, genres = listOf("Children")),
        )
        val comedy = show(10, "Comedy", genres = listOf("Comedy"), popularity = 99)
        val childrenLow = show(11, "Kids A", genres = listOf("Children"), popularity = 10)
        val childrenHigh = show(12, "Kids B", genres = listOf("Children"), popularity = 80)
        val horror = show(13, "Horror", genres = listOf("Horror"), popularity = 100)

        assertEquals(
            listOf(childrenHigh, childrenLow, comedy), // Children vale 2, Comedy vale 1, Horror fica fora
            recommend(results, listOf(comedy, horror, childrenLow, childrenHigh)),
        )
    }

    @Test
    fun `nao repete quem ja esta na busca e completa so ate o total`() {
        val results = (1..18).map { show(it, genres = listOf("Drama")) }
        val candidates = (1..40).map { show(it, "S$it", genres = listOf("Drama")) }

        val recommended = recommend(results, candidates, total = 20)

        assertEquals(listOf(19, 20), recommended.map { it.id })
    }

    @Test
    fun `so recomenda idiomas que aparecem na busca`() {
        val results = listOf(show(1, genres = listOf("Drama"), language = "English"))
        val english = show(2, "Silo", genres = listOf("Drama"), language = "English", popularity = 50)
        val chinese = show(3, "Xian Ni", genres = listOf("Drama"), language = "Chinese", popularity = 99)

        assertEquals(listOf(english), recommend(results, listOf(chinese, english)))
    }

    @Test
    fun `busca sem genero nao recomenda nada`() {
        assertTrue(recommend(listOf(show(1)), listOf(show(2, genres = listOf("Drama")))).isEmpty())
    }
}
