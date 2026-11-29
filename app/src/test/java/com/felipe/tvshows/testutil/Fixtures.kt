package com.felipe.tvshows.testutil

import com.felipe.tvshows.domain.model.Show

fun show(
    id: Int = 1,
    name: String = "Postman Pat",
    summary: String? = "<p><b>Postman Pat</b> delivers.</p>",
    genres: List<String> = emptyList(),
    rating: Double? = null,
    popularity: Int? = null,
    language: String? = null,
    channel: String? = null,
) = Show(
    id = id,
    name = name,
    imageUrl = "https://static.tvmaze.com/uploads/images/medium_portrait/33/83501.jpg",
    summaryHtml = summary,
    url = "https://www.tvmaze.com/shows/$id/postman-pat",
    genres = genres,
    rating = rating,
    popularity = popularity,
    language = language,
    channel = channel,
)
