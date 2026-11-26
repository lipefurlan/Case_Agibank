package br.com.agibankcase.backend.ai

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Positive
import jakarta.validation.constraints.Size

/** Dados da série que o app manda (vêm do TVmaze). */
data class ShowInfo(
    @field:NotNull @field:Positive
    val showId: Int?,
    @field:NotBlank @field:Size(max = 200)
    val name: String?,
    @field:Size(max = 3000) // sinopse já sem HTML
    val summary: String? = null,
    @field:Size(max = 10)
    val genres: List<@Size(max = 40) String> = emptyList(),
    @field:Pattern(regexp = "pt|en", message = "deve ser pt ou en")
    val language: String = "pt",
)

/** Selo mostrado no app junto da opinião. */
enum class Verdict { yes, maybe, skip }

data class Insight(val verdict: Verdict?, val text: String)

data class InsightResponse(val text: String, val verdict: Verdict?, val cached: Boolean)

data class SimilarShow(val name: String, val reason: String)

data class SimilarResponse(val suggestions: List<SimilarShow>, val cached: Boolean)
