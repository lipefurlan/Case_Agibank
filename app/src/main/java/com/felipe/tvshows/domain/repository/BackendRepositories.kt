package com.felipe.tvshows.domain.repository

import com.felipe.tvshows.domain.model.ReviewSummary
import com.felipe.tvshows.domain.model.Show

/**
 * Extras que dependem do backend próprio (FastAPI no Railway).
 * Regra de ouro: se o backend cair, só estas funções falham. Lista e detalhe continuam.
 */
interface InsightRepository {
    /** `true` quando o app foi compilado com uma URL de backend (local.properties). */
    val isEnabled: Boolean

    /** Pergunta à IA se vale a pena assistir. `language` = "pt" ou "en". */
    suspend fun getInsight(show: Show, language: String): String
}

interface ReviewRepository {
    val isEnabled: Boolean
    suspend fun getReviews(showId: Int): ReviewSummary
    suspend fun saveReview(showId: Int, rating: Int, text: String?): ReviewSummary
}

/** Erro 429 do backend: o aparelho passou do limite diário de perguntas à IA. */
class RateLimitedException : Exception("rate limited")
