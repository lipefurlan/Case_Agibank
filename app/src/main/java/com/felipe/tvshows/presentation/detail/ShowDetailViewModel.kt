package com.felipe.tvshows.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.felipe.tvshows.domain.usecase.GetShowUseCase
import com.felipe.tvshows.util.HtmlSummary
import com.felipe.tvshows.util.toErrorKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel do detalhe. Recebe só o `showId` (via Koin, vindo dos arguments do Fragment)
 * e pede a série ao repositório, que normalmente já a tem em memória da lista.
 */
class ShowDetailViewModel(
    private val showId: Int,
    private val getShow: GetShowUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ShowDetailUiState>(ShowDetailUiState.Loading)
    val uiState: StateFlow<ShowDetailUiState> = _uiState.asStateFlow()

    init {
        loadShow()
    }

    fun retry() = loadShow()

    private fun loadShow() {
        viewModelScope.launch {
            _uiState.value = ShowDetailUiState.Loading
            _uiState.value = try {
                val show = getShow(showId)
                ShowDetailUiState.Success(show, HtmlSummary.parse(show.summaryHtml))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ShowDetailUiState.Error(e.toErrorKind())
            }
        }
    }
}
