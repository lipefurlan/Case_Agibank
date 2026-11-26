package com.felipe.tvshows.presentation.detail

import com.felipe.tvshows.domain.model.ErrorKind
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
