package com.felipe.tvshows.domain.model

/** Review anônima: o autor é o aparelho (um UUID gerado na primeira abertura do app). */
data class Review(
    val rating: Int,
    val text: String?,
    val createdAt: String,
    val mine: Boolean,
)

data class ReviewSummary(
    val average: Double?,
    val count: Int,
    val reviews: List<Review>,
) {
    val mine: Review? get() = reviews.firstOrNull { it.mine }
}
