package com.felipe.tvshows.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.felipe.tvshows.domain.repository.InsightRepository
import com.felipe.tvshows.domain.repository.RateLimitedException
import com.felipe.tvshows.domain.repository.ReviewRepository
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
 *
 * Três StateFlows independentes: o detalhe em si, a IA e as reviews. Assim um erro no
 * backend opcional nunca derruba a tela principal.
 */
class ShowDetailViewModel(
    private val showId: Int,
    private val getShow: GetShowUseCase,
    private val insightRepository: InsightRepository,
    private val reviewRepository: ReviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ShowDetailUiState>(ShowDetailUiState.Loading)
    val uiState: StateFlow<ShowDetailUiState> = _uiState.asStateFlow()

    private val _insight = MutableStateFlow<InsightUiState>(
        if (insightRepository.isEnabled) InsightUiState.Idle else InsightUiState.Hidden,
    )
    val insight: StateFlow<InsightUiState> = _insight.asStateFlow()

    private val _reviews = MutableStateFlow<ReviewsUiState>(
        if (reviewRepository.isEnabled) ReviewsUiState.Loading else ReviewsUiState.Hidden,
    )
    val reviews: StateFlow<ReviewsUiState> = _reviews.asStateFlow()

    init {
        loadShow()
        if (reviewRepository.isEnabled) loadReviews()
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

    /** `language` vem da tela ("pt" ou "en"), para a IA responder no idioma do app. */
    fun askInsight(language: String) {
        val show = (_uiState.value as? ShowDetailUiState.Success)?.show ?: return
        if (_insight.value is InsightUiState.Loading || _insight.value is InsightUiState.Hidden) return
        viewModelScope.launch {
            _insight.value = InsightUiState.Loading
            _insight.value = try {
                InsightUiState.Ready(insightRepository.getInsight(show, language))
            } catch (e: CancellationException) {
                throw e
            } catch (e: RateLimitedException) {
                InsightUiState.Error(limitReached = true)
            } catch (e: Exception) {
                InsightUiState.Error(limitReached = false)
            }
        }
    }

    fun loadReviews() {
        viewModelScope.launch {
            _reviews.value = ReviewsUiState.Loading
            _reviews.value = try {
                ReviewsUiState.Ready(reviewRepository.getReviews(showId))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ReviewsUiState.Error
            }
        }
    }

    fun saveReview(rating: Int, text: String?) {
        val current = _reviews.value as? ReviewsUiState.Ready ?: return
        if (current.sending || rating !in 1..5) return
        viewModelScope.launch {
            _reviews.value = current.copy(sending = true)
            _reviews.value = try {
                ReviewsUiState.Ready(reviewRepository.saveReview(showId, rating, text))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                current.copy(sending = false) // mantém o que já estava na tela
            }
        }
    }
}
