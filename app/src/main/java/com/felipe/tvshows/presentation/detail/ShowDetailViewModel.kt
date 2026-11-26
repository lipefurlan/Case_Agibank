package com.felipe.tvshows.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.usecase.GetShowExtrasUseCase
import com.felipe.tvshows.domain.usecase.GetShowUseCase
import com.felipe.tvshows.domain.usecase.GetSimilarShowsUseCase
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
 *
 * Elenco/episódios e "parecidas" têm StateFlows próprios: são extras, e uma falha neles
 * nunca derruba a tela principal.
 */
class ShowDetailViewModel(
    private val showId: Int,
    private val getShow: GetShowUseCase,
    private val getShowExtras: GetShowExtrasUseCase,
    private val getSimilarShows: GetSimilarShowsUseCase,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ShowDetailUiState>(ShowDetailUiState.Loading)
    val uiState: StateFlow<ShowDetailUiState> = _uiState.asStateFlow()

    private val _extras = MutableStateFlow<ExtrasUiState>(ExtrasUiState.Loading)
    val extras: StateFlow<ExtrasUiState> = _extras.asStateFlow()

    private val _similar = MutableStateFlow<List<Show>>(emptyList())
    val similar: StateFlow<List<Show>> = _similar.asStateFlow()

    init {
        loadShow()
        loadExtras()
    }

    fun retry() = loadShow()

    private fun loadShow() {
        viewModelScope.launch {
            _uiState.value = ShowDetailUiState.Loading
            _uiState.value = try {
                val show = getShow(showId)
                loadSimilar(show)
                ShowDetailUiState.Success(show, HtmlSummary.parse(show.summaryHtml))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ShowDetailUiState.Error(e.toErrorKind())
            }
        }
    }

    private fun loadExtras() {
        viewModelScope.launch {
            _extras.value = try {
                val extras = getShowExtras(showId)
                if (extras.cast.isEmpty() && extras.episodeCount == 0) ExtrasUiState.Hidden else ExtrasUiState.Ready(extras)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExtrasUiState.Hidden
            }
        }
    }

    private fun loadSimilar(show: Show) {
        viewModelScope.launch {
            _similar.value = try {
                getSimilarShows(show)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }
    }
}
