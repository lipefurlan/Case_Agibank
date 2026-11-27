package com.felipe.tvshows.domain.model

/** Resposta da IA para "Vale a pena assistir?". `verdict` é opcional: o backend pode não mandar. */
data class Insight(
    val text: String,
    val verdict: Verdict?,
)

enum class Verdict {
    YES, MAYBE, SKIP;

    companion object {
        /** "yes" | "maybe" | "skip" -> enum. Qualquer outro valor vira null (a tela só não mostra o selo). */
        fun from(value: String?): Verdict? = entries.firstOrNull { it.name.equals(value, ignoreCase = true) }
    }
}
