package com.felipe.tvshows.data.backend

import com.felipe.tvshows.domain.model.Insight
import com.felipe.tvshows.domain.model.Review
import com.felipe.tvshows.domain.model.ReviewSummary
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.model.Verdict
import com.felipe.tvshows.domain.repository.AiUnavailableException
import com.felipe.tvshows.domain.repository.InsightRepository
import com.felipe.tvshows.domain.repository.RateLimitedException
import com.felipe.tvshows.domain.repository.ReviewRepository
import com.felipe.tvshows.util.HTTP_TOO_MANY_REQUESTS
import com.felipe.tvshows.util.HtmlSummary
import retrofit2.HttpException

class InsightRepositoryImpl(
    private val api: BackendApi,
    override val isEnabled: Boolean,
) : InsightRepository {

    override suspend fun getInsight(show: Show, language: String): Insight = try {
        api.insight(
            InsightRequestDto(
                showId = show.id,
                name = show.name,
                // Mandamos o texto já sem HTML: menos tokens para a IA e nada de tag no prompt.
                summary = HtmlSummary.parse(show.summaryHtml).joinToString("\n") { it.plainText }.ifBlank { null },
                genres = show.genres,
                language = language,
            ),
        ).let { Insight(text = it.text, verdict = Verdict.from(it.verdict)) }
    } catch (e: HttpException) {
        // Traduz o código HTTP em erro de domínio: o ViewModel não precisa saber de HTTP.
        throw when (e.code()) {
            HTTP_TOO_MANY_REQUESTS -> RateLimitedException()
            503 -> AiUnavailableException()
            else -> e
        }
    }
}

class ReviewRepositoryImpl(
    private val api: BackendApi,
    override val isEnabled: Boolean,
) : ReviewRepository {

    override suspend fun getReviews(showId: Int): ReviewSummary = api.reviews(showId).toDomain()

    override suspend fun saveReview(showId: Int, rating: Int, text: String?): ReviewSummary =
        api.saveReview(showId, ReviewRequestDto(rating = rating, text = text?.trim()?.ifBlank { null })).toDomain()
}

internal fun ReviewsResponseDto.toDomain() = ReviewSummary(
    average = average,
    count = count,
    reviews = reviews.map { Review(rating = it.rating, text = it.text, createdAt = it.createdAt, mine = it.mine) },
)
