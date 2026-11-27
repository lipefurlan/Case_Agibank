package com.felipe.tvshows.presentation.list

import com.felipe.tvshows.testutil.show
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HeroSelectionTest {

    private val favorites = listOf(show(id = 100, name = "Severance"), show(id = 101, name = "Dark"))

    @Test
    fun `usa a busca ordenada pela nota quando ha series suficientes com poster`() {
        val results = listOf(
            show(id = 1, rating = 6.0),
            show(id = 2, rating = null),
            show(id = 3, rating = 8.5),
            show(id = 4, rating = 7.1),
        )

        val hero = selectHeroShows(results, favorites)

        assertTrue(hero.fromSearch)
        assertEquals(listOf(3, 4, 1, 2), hero.shows.map { it.id })
    }

    @Test
    fun `ignora series sem poster e limita a seis`() {
        val results = (1..10).map { show(id = it, rating = it.toDouble()) } +
            show(id = 99, rating = 10.0).copy(imageUrl = null)

        val hero = selectHeroShows(results, favorites)

        assertEquals(HERO_MAX, hero.shows.size)
        assertFalse(hero.shows.any { it.id == 99 })
        assertEquals(10, hero.shows.first().id)
    }

    @Test
    fun `cai para as favoritas quando a busca tem poucos posteres`() {
        val results = listOf(show(id = 1), show(id = 2).copy(imageUrl = null))

        val hero = selectHeroShows(results, favorites)

        assertFalse(hero.fromSearch)
        assertEquals(favorites, hero.shows)
    }

    @Test
    fun `sem favoritas usa o que a busca tiver`() {
        val results = listOf(show(id = 1))

        val hero = selectHeroShows(results, emptyList())

        assertTrue(hero.fromSearch)
        assertEquals(listOf(1), hero.shows.map { it.id })
    }
}
