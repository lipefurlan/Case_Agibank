package com.felipe.tvshows.data

import com.felipe.tvshows.data.mapper.hostName
import com.felipe.tvshows.data.mapper.streamingOptions
import com.felipe.tvshows.data.mapper.toDomain
import com.felipe.tvshows.data.mapper.toExtras
import com.felipe.tvshows.data.remote.dto.CastDto
import com.felipe.tvshows.data.remote.dto.ChannelDto
import com.felipe.tvshows.data.remote.dto.CharacterDto
import com.felipe.tvshows.data.remote.dto.EmbeddedDto
import com.felipe.tvshows.data.remote.dto.PersonDto
import com.felipe.tvshows.data.remote.dto.ShowWithEmbedsDto
import com.felipe.tvshows.domain.model.StreamingOption
import com.felipe.tvshows.data.remote.dto.ImageDto
import com.felipe.tvshows.data.remote.dto.RatingDto
import com.felipe.tvshows.data.remote.dto.ShowDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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

    @Test
    fun `elenco usa a foto do personagem quando a pessoa nao tem`() {
        val dto = ShowWithEmbedsDto(
            id = 1,
            embedded = EmbeddedDto(
                cast = listOf(
                    CastDto(PersonDto("Ana"), CharacterDto("Maria", ImageDto(medium = "http://img/maria.jpg"))),
                    CastDto(PersonDto("Ana"), CharacterDto("Outra")), // mesma pessoa, dois papéis
                ),
            ),
        )

        val extras = dto.toExtras()

        assertEquals(1, extras.cast.size)
        assertEquals("https://img/maria.jpg", extras.cast.single().imageUrl)
        assertEquals(0, extras.episodeCount)
    }

    @Test
    fun `sem _embedded vira extras vazio`() {
        val extras = ShowWithEmbedsDto(id = 1).toExtras()

        assertTrue(extras.cast.isEmpty())
        assertEquals(0, extras.seasonCount)
    }

    @Test
    fun `streaming junta webChannel e emissora sem repetir link`() {
        val dto = ShowDto(
            id = 1,
            name = "x",
            webChannel = ChannelDto(name = "Netflix", officialSite = "http://www.netflix.com/title/1"),
            network = ChannelDto(name = "Mesmo link", officialSite = "https://www.netflix.com/title/1/"),
        )

        assertEquals(listOf(StreamingOption("Netflix", "https://www.netflix.com/title/1")), dto.streamingOptions())
    }

    @Test
    fun `sem canal com link usa o site oficial`() {
        val dto = ShowDto(id = 1, name = "x", network = ChannelDto(name = "BBC"), officialSite = "https://www.bbc.co.uk/pat")

        assertEquals(listOf(StreamingOption("bbc.co.uk", "https://www.bbc.co.uk/pat")), dto.streamingOptions())
    }

    @Test
    fun `sem nenhum link a lista fica vazia`() {
        assertTrue(ShowDto(id = 1, name = "x").streamingOptions().isEmpty())
        assertEquals("netflix.com", hostName("https://www.netflix.com/title/1"))
    }
}
