package com.felipe.tvshows.presentation.detail

import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.domain.model.Insight
import com.felipe.tvshows.domain.model.ReviewSummary
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.model.ShowExtras
import com.felipe.tvshows.util.HtmlSummary

sealed interface ShowDetailUiState {
    data object Loading : ShowDetailUiState
    data class Error(val kind: ErrorKind) : ShowDetailUiState

    /** `paragraphs` é o summary já convertido de HTML para texto com negrito/itálico. */
    data class Success(
        val show: Show,
        val paragraphs: List<HtmlSummary.Paragraph>,
    ) : ShowDetailUiState
}

/** Elenco e episódios. Separado do detalhe: se falhar, a seção some e o resto continua. */
sealed interface ExtrasUiState {
    data object Loading : ExtrasUiState
    data class Ready(val extras: ShowExtras) : ExtrasUiState
    data object Hidden : ExtrasUiState
}

/** Estado do bloco "Vale a pena assistir?". Fica separado: falhar aqui não afeta o detalhe. */
sealed interface InsightUiState {
    data object Hidden : InsightUiState // app compilado sem backend
    data object Idle : InsightUiState
    data object Loading : InsightUiState
    data class Ready(val insight: Insight) : InsightUiState
    data class Error(val reason: InsightFailure) : InsightUiState
}

enum class InsightFailure { LIMIT, UNAVAILABLE, OTHER }

sealed interface ReviewsUiState {
    data object Hidden : ReviewsUiState
    data object Loading : ReviewsUiState
    data class Ready(val summary: ReviewSummary, val sending: Boolean = false, val sendFailed: Boolean = false) : ReviewsUiState
    data object Error : ReviewsUiState
}
