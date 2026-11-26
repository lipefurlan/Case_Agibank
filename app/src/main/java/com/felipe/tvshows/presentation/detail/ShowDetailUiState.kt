package com.felipe.tvshows.presentation.detail

import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.domain.model.ReviewSummary
import com.felipe.tvshows.domain.model.Show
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

/** Estado do botão "Vale a pena assistir?". Fica separado: falhar aqui não afeta o detalhe. */
sealed interface InsightUiState {
    data object Hidden : InsightUiState // app compilado sem backend
    data object Idle : InsightUiState
    data object Loading : InsightUiState
    data class Ready(val text: String) : InsightUiState
    data class Error(val limitReached: Boolean) : InsightUiState
}

sealed interface ReviewsUiState {
    data object Hidden : ReviewsUiState
    data object Loading : ReviewsUiState
    data class Ready(val summary: ReviewSummary, val sending: Boolean = false) : ReviewsUiState
    data object Error : ReviewsUiState
}
