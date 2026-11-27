package br.com.agibankcase.backend.review

import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.Instant

// DTOs da API. O Jackson converte para snake_case (application.yml).

data class ReviewRequest(
    @field:NotNull @field:Min(1) @field:Max(5)
    val rating: Int?,
    @field:Size(max = 1000)
    val text: String? = null,
)

data class ReviewItem(
    val rating: Int,
    val text: String?,
    val createdAt: Instant,
    val mine: Boolean,
)

data class ReviewsSummary(
    val average: Double?,
    val count: Long,
    val reviews: List<ReviewItem>,
)
