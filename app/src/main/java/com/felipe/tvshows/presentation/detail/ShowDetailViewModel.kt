package com.felipe.tvshows.presentation.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.repository.AiUnavailableException
import com.felipe.tvshows.domain.repository.InsightRepository
import com.felipe.tvshows.domain.repository.RateLimitedException
import com.felipe.tvshows.domain.repository.ReviewRepository
import com.felipe.tvshows.domain.usecase.GetShowExtrasUseCase
import com.felipe.tvshows.domain.usecase.GetShowUseCase
import com.felipe.tvshows.domain.usecase.GetSimilarShowsUseCase
import com.felipe.tvshows.util.HtmlSummary
import com.felipe.tvshows.util.toErrorKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * ViewModel do detalhe. Recebe só o `showId` (via Koin, vindo dos arguments do Fragment)
 * e pede a série ao repositório, que normalmente já a tem em memória da lista.
 *
 * Elenco/episódios, "parecidas", IA e reviews têm StateFlows próprios: são extras, e uma
 * falha neles (ou o backend fora do ar) nunca derruba a tela principal.
 */
class ShowDetailViewModel(
    private val showId: Int,
    private val getShow: GetShowUseCase,
    private val getShowExtras: GetShowExtrasUseCase,
    private val getSimilarShows: GetSimilarShowsUseCase,
    private val insightRepository: InsightRepository,
    private val reviewRepository: ReviewRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ShowDetailUiState>(ShowDetailUiState.Loading)
    val uiState: StateFlow<ShowDetailUiState> = _uiState.asStateFlow()

    private val _extras = MutableStateFlow<ExtrasUiState>(ExtrasUiState.Loading)
    val extras: StateFlow<ExtrasUiState> = _extras.asStateFlow()

    private val _similar = MutableStateFlow<List<Show>>(emptyList())
    val similar: StateFlow<List<Show>> = _similar.asStateFlow()

    private val _insight = MutableStateFlow<InsightUiState>(
        if (insightRepository.isEnabled) InsightUiState.Idle else InsightUiState.Hidden,
    )
    val insight: StateFlow<InsightUiState> = _insight.asStateFlow()

    private val _reviews = MutableStateFlow<ReviewsUiState>(
        if (reviewRepository.isEnabled) ReviewsUiState.Loading else ReviewsUiState.Hidden,
    )
    val reviews: StateFlow<ReviewsUiState> = _reviews.asStateFlow()

    // Declarado ANTES do init: o Kotlin roda os inicializadores na ordem do arquivo. Se ficasse
    // depois, o "= null" apagaria o Job que o init acabou de guardar, e o retry não o veria.
    private var loadJob: Job? = null

    init {
        loadShow()
        loadExtras()
        if (reviewRepository.isEnabled) loadReviews()
    }

    /** Toques repetidos em "Tentar novamente" não disparam uma segunda carga enquanto a primeira roda. */
    fun retry() {
        if (loadJob?.isActive == true) return
        loadShow()
    }

    private fun loadShow() {
        loadJob = viewModelScope.launch {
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
                InsightUiState.Error(InsightFailure.LIMIT)
            } catch (e: AiUnavailableException) {
                InsightUiState.Error(InsightFailure.UNAVAILABLE)
            } catch (e: Exception) {
                InsightUiState.Error(InsightFailure.OTHER)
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
            _reviews.value = current.copy(sending = true, sendFailed = false)
            _reviews.value = try {
                ReviewsUiState.Ready(reviewRepository.saveReview(showId, rating, text))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                current.copy(sending = false, sendFailed = true) // mantém o que já estava na tela
            }
        }
    }
}
