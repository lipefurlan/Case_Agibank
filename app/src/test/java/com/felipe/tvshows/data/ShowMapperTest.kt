package com.felipe.tvshows.data

import com.felipe.tvshows.data.mapper.toDomain
import com.felipe.tvshows.data.remote.dto.ImageDto
import com.felipe.tvshows.data.remote.dto.RatingDto
import com.felipe.tvshows.data.remote.dto.ShowDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** Transformação dos dados da API: o JSON do TVmaze (DTO) vira o modelo do app (Show). */
class ShowMapperTest {

    @Test
    fun `mapeia os campos principais`() {
        val dto = ShowDto(
            id = 9551,
            name = "Postman Pat",
            url = "https://www.tvmaze.com/shows/9551/postman-pat",
            summary = "<p>Pat.</p>",
            image = ImageDto(medium = "https://img/medium.jpg", original = "https://img/original.jpg"),
            genres = listOf("Children"),
            premiered = "1981-09-16",
            language = "English",
            rating = RatingDto(7.5),
        )

        val show = dto.toDomain()

        assertEquals(9551, show.id)
        assertEquals("https://img/medium.jpg", show.imageUrl)
        assertEquals("1981", show.premieredYear)
        assertEquals(7.5, show.rating!!, 0.0)
        assertEquals(listOf("Children"), show.genres)
    }

    @Test
    fun `imagem e summary ausentes viram null`() {
        val show = ShowDto(id = 1, name = "Sem nada", summary = "  ").toDomain()

        assertNull(show.imageUrl)
        assertNull(show.summaryHtml)
        assertNull(show.premieredYear)
        // Sem url na API, montamos a página do TVmaze pelo id.
        assertEquals("https://www.tvmaze.com/shows/1", show.url)
    }

    @Test
    fun `imagem http vira https`() {
        val show = ShowDto(id = 1, name = "x", image = ImageDto(medium = "http://static.tvmaze.com/a.jpg")).toDomain()

        assertEquals("https://static.tvmaze.com/a.jpg", show.imageUrl)
    }
}
