package com.felipe.tvshows.data.local

import com.felipe.tvshows.data.remote.dto.ChannelDto
import com.felipe.tvshows.data.remote.dto.ImageDto
import com.felipe.tvshows.data.remote.dto.RatingDto
import com.felipe.tvshows.data.remote.dto.ShowDto

/**
 * Easter egg: as séries favoritas do autor, que aparecem no carrossel do topo.
 *
 * Ficam embutidas no app (em vez de 5 chamadas ao TVmaze na abertura) por três motivos:
 * o carrossel aparece na hora, funciona offline e não gasta o limite do TVmaze
 * (cerca de 20 chamadas a cada 10 s por IP), que fica para a busca e o Top 10.
 *
 * Os dados são uma cópia do `singlesearch/shows` do TVmaze (29/11/2026), no mesmo formato do DTO,
 * então passam pelo mesmo mapper que as respostas da API. Os pôsteres continuam vindo da
 * internet (static.tvmaze.com); offline aparecem as iniciais no lugar.
 */
internal val FAVORITES_SEED: List<ShowDto> = listOf(
    ShowDto(
        id = 38052,
        name = "Silo",
        url = "https://www.tvmaze.com/shows/38052/silo",
        summary = "<p><b>Silo</b> depicts a ruined and toxic future, when thousands of people live in a giant silo deep underground. After its sheriff breaks a cardinal rule and residents die mysteriously, engineer Juliette starts to uncover shocking secrets and the truth about the silo.</p>",
        image = ImageDto(
            medium = "https://static.tvmaze.com/uploads/images/medium_portrait/631/1577677.jpg",
            original = "https://static.tvmaze.com/uploads/images/original_untouched/631/1577677.jpg",
        ),
        genres = listOf("Drama", "Science-Fiction", "Mystery"),
        premiered = "2023-05-05",
        language = "English",
        rating = RatingDto(average = 8.0),
        officialSite = "https://tv.apple.com/us/show/silo/umc.cmc.3yksgc857px0k0rqe5zd4jice",
        network = null,
        webChannel = ChannelDto(id = 310, name = "Apple TV", officialSite = "https://tv.apple.com/"),
        weight = 100,
    ),
    ShowDto(
        id = 44933,
        name = "Severance",
        url = "https://www.tvmaze.com/shows/44933/severance",
        summary = "<p>Mark Scout leads a team at Lumon Industries, whose employees have undergone a severance procedure, which surgically divides their memories between their work and personal lives. This daring experiment in \"work-life balance\" is called into question as Mark finds himself at the center of an unraveling mystery that will force him to confront the true nature of his work… and of himself.</p>",
        image = ImageDto(
            medium = "https://static.tvmaze.com/uploads/images/medium_portrait/548/1371406.jpg",
            original = "https://static.tvmaze.com/uploads/images/original_untouched/548/1371406.jpg",
        ),
        genres = listOf("Drama", "Science-Fiction", "Mystery"),
        premiered = "2022-02-18",
        language = "English",
        rating = RatingDto(average = 7.7),
        officialSite = "https://tv.apple.com/show/severance/umc.cmc.1srk2goyh2q2zdxcx605w8vtx",
        network = null,
        webChannel = ChannelDto(id = 310, name = "Apple TV", officialSite = "https://tv.apple.com/"),
        weight = 100,
    ),
    ShowDto(
        id = 44458,
        name = "Ted Lasso",
        url = "https://www.tvmaze.com/shows/44458/ted-lasso",
        summary = "<p><b>Ted Lasso </b>centers on an idealistic — and clueless — all-American football coach hired to manage an English football club — despite having no soccer coaching experience at all.</p>",
        image = ImageDto(
            medium = "https://static.tvmaze.com/uploads/images/medium_portrait/634/1585930.jpg",
            original = "https://static.tvmaze.com/uploads/images/original_untouched/634/1585930.jpg",
        ),
        genres = listOf("Drama", "Comedy", "Sports"),
        premiered = "2020-08-14",
        language = "English",
        rating = RatingDto(average = 8.1),
        officialSite = "https://tv.apple.com/show/ted-lasso/umc.cmc.vtoh0mn0xn7t3c643xqonfzy",
        network = null,
        webChannel = ChannelDto(id = 310, name = "Apple TV", officialSite = "https://tv.apple.com/"),
        weight = 100,
    ),
    ShowDto(
        id = 66811,
        name = "Nocturne",
        url = "https://www.tvmaze.com/shows/66811/nocturne",
        summary = "<p><b>Nocturne</b> tells the story of Jonah Lynn, an ex-soldier turned homicide detective who, tired of working the tough streets of Philadelphia, moves to a small town in Western Pennsylvania for a quiet life. But, as the town and his family come under attack from the diabolically cunning serial killer Jurek Walter, Jonah must protect all that he holds dear. When the desperate search for Jurek's last missing victim forces Jonah to send his adopted daughter, FBI Agent Saga Bauer, up against Jurek, how far will Jonah go?</p>",
        image = ImageDto(
            medium = "https://static.tvmaze.com/uploads/images/medium_portrait/643/1609134.jpg",
            original = "https://static.tvmaze.com/uploads/images/original_untouched/643/1609134.jpg",
        ),
        genres = listOf("Drama", "Crime", "Thriller"),
        premiered = "2026-10-30",
        language = "English",
        rating = RatingDto(average = 7.3),
        officialSite = "https://tv.apple.com/us/show/nocturne/umc.cmc.4cfsq1juke72zutv5xp0pw3rj",
        network = null,
        webChannel = ChannelDto(id = 310, name = "Apple TV", officialSite = "https://tv.apple.com/"),
        weight = 100,
    ),
    ShowDto(
        id = 17861,
        name = "Dark",
        url = "https://www.tvmaze.com/shows/17861/dark",
        summary = "<p>A family saga with a supernatural twist, <b>Dark</b> is set in a German town in present day where the disappearance of two young children exposes the double lives and fractured relationships among four families.</p>",
        image = ImageDto(
            medium = "https://static.tvmaze.com/uploads/images/medium_portrait/504/1262352.jpg",
            original = "https://static.tvmaze.com/uploads/images/original_untouched/504/1262352.jpg",
        ),
        genres = listOf("Drama", "Science-Fiction", "Supernatural"),
        premiered = "2017-12-01",
        language = "German",
        rating = RatingDto(average = 8.2),
        officialSite = "https://www.netflix.com/title/80100172",
        network = null,
        webChannel = ChannelDto(id = 1, name = "Netflix", officialSite = "https://www.netflix.com/"),
        weight = 99,
    ),
)
