package com.felipe.tvshows.data.backend

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path

/**
 * Segundo Retrofit, apontando para o NOSSO backend (pasta /backend do repositório).
 * O header X-Device-Id é colocado por um interceptor do OkHttp (veja o AppModule),
 * então não aparece aqui em cada função.
 */
interface BackendApi {

    @POST("ai/insight")
    suspend fun insight(@Body body: InsightRequestDto): InsightResponseDto

    @GET("shows/{id}/reviews")
    suspend fun reviews(@Path("id") showId: Int): ReviewsResponseDto

    @POST("shows/{id}/reviews")
    suspend fun saveReview(@Path("id") showId: Int, @Body body: ReviewRequestDto): ReviewsResponseDto
}

@Serializable
data class InsightRequestDto(
    @SerialName("show_id") val showId: Int,
    val name: String,
    val summary: String?,
    val genres: List<String>,
    val language: String,
)

@Serializable
data class InsightResponseDto(
    val text: String,
    /** "yes" | "maybe" | "skip". Opcional no contrato. */
    val verdict: String? = null,
    val cached: Boolean = false,
)

@Serializable
data class ReviewRequestDto(
    val rating: Int,
    val text: String? = null,
)

@Serializable
data class ReviewDto(
    val rating: Int,
    val text: String? = null,
    @SerialName("created_at") val createdAt: String,
    val mine: Boolean = false,
)

@Serializable
data class ReviewsResponseDto(
    val average: Double? = null,
    val count: Int = 0,
    val reviews: List<ReviewDto> = emptyList(),
)
