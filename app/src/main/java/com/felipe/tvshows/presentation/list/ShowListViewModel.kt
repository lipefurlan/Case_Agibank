package com.felipe.tvshows.presentation.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.usecase.GetAiringThisWeekUseCase
import com.felipe.tvshows.domain.usecase.GetFavoriteShowsUseCase
import com.felipe.tvshows.domain.usecase.RecommendShowsUseCase
import com.felipe.tvshows.domain.usecase.SearchShowsUseCase
import com.felipe.tvshows.util.toErrorKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * ViewModel da lista.
 *
 * Por que sobrevive à rotação sem refazer a chamada? Quando o celular gira, o Android destrói
 * e recria a Activity e os Fragments, mas o ViewModel fica guardado no ViewModelStore. O
 * `init` só roda uma vez; a tela nova apenas volta a ler o `uiState`, que já tem a lista.
 *
 * StateFlow é como um BehaviorSubject do RxJS/Angular: sempre tem um valor atual e avisa
 * quem está observando quando muda. A tela só lê (`uiState`); só o ViewModel escreve (`_uiState`).
 */
class ShowListViewModel(
    private val searchShows: SearchShowsUseCase,
    private val getFavoriteShows: GetFavoriteShowsUseCase,
    private val getAiringThisWeek: GetAiringThisWeekUseCase,
    private val recommendShows: RecommendShowsUseCase,
) : ViewModel() {

    /**
     * O que está escrito no campo de busca. A tela mostra este texto; a busca de verdade só
     * dispara 400 ms depois da última tecla (debounce), para não chamar a API a cada letra.
     * Campo vazio volta para a busca padrão ("postman", a do case).
     */
    private val _query = MutableStateFlow("")
    val query: StateFlow<String> = _query.asStateFlow()

    /** Termo que foi de fato buscado (aparece em "Busca: …" e na mensagem de lista vazia). */
    private val _searchedTerm = MutableStateFlow(DEFAULT_QUERY)
    val searchedTerm: StateFlow<String> = _searchedTerm.asStateFlow()

    private val _uiState = MutableStateFlow<ShowListUiState>(ShowListUiState.Loading)
    val uiState: StateFlow<ShowListUiState> = _uiState.asStateFlow()

    /**
     * Easter egg: o carrossel do topo mostra as séries favoritas do autor (embutidas no app).
     * Se por algum motivo vier vazio, a tela usa as séries da busca no carrossel.
     */
    private val _favorites = MutableStateFlow<List<Show>>(emptyList())
    val favorites: StateFlow<List<Show>> = _favorites.asStateFlow()

    /**
     * Séries com episódio nos últimos 7 dias, da mais popular para a menos. Se a agenda falhar, fica vazia:
     * a tela só esconde o Top 10 e os recomendados, a busca continua funcionando.
     */
    private val airingThisWeek = MutableStateFlow<List<Show>>(emptyList())

    /** "Top 10 da semana": as 10 mais populares da semana. */
    val trending: StateFlow<List<Show>> = airingThisWeek
        .map { it.take(TRENDING_SIZE) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * "Recomendados": completa os resultados da busca até 20, com séries dos mesmos gêneros.
     * `combine` recalcula quando a busca OU a agenda muda (como um combineLatest do RxJS):
     * não importa qual das duas chamadas termina primeiro.
     */
    val recommended: StateFlow<List<Show>> = combine(_uiState, airingThisWeek, _favorites) { state, airing, favorites ->
        val results = (state as? ShowListUiState.Success)?.shows ?: return@combine emptyList()
        recommendShows(results, candidates = airing + favorites)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var loadJob: Job? = null
    private var trendingJob: Job? = null

    /**
     * Abertura em um carregamento só (antes as seções apareciam em 3 etapas):
     *  - favoritas: vêm embutidas no app, então chegam na hora, sem rede;
     *  - busca "postman" e Top 10 saem juntos, em paralelo;
     *  - a tela sai do Loading quando a busca termina e o Top 10 também (ou após
     *    [EXTRAS_WAIT_MS], para um celular lento não ficar preso; o Top 10 entra depois).
     * O erro de tela cheia continua dependendo só da busca, que é o requisito do case.
     */
    init {
        viewModelScope.launch {
            _favorites.value = try {
                getFavoriteShows()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }
        // No viewModelScope (e não dentro da busca): uma busca cancelada não cancela o Top 10.
        trendingJob = viewModelScope.launch {
            airingThisWeek.value = try {
                getAiringThisWeek()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }
        load()
    }

    /** Botões "Tentar novamente" (erro) e "Atualizar" (vazio). */
    fun retry() = load()

    /** Chamado a cada tecla no campo de busca. */
    fun onQueryChange(text: String) {
        _query.value = text
        val term = text.trim().ifEmpty { DEFAULT_QUERY }
        // Só mudou espaço/maiúscula do mesmo termo já na tela: não refaz a chamada.
        if (term.equals(_searchedTerm.value, ignoreCase = true) && _uiState.value is ShowListUiState.Success) {
            loadJob?.cancel()
            return
        }
        // Cancela a busca anterior (ainda esperando ou já na rede): só a última tecla vale.
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MS)
            _searchedTerm.value = term
            fetch(term)
        }
    }

    /** Teclado "Buscar": não espera o debounce. */
    fun searchNow() {
        loadJob?.cancel()
        _searchedTerm.value = _query.value.trim().ifEmpty { DEFAULT_QUERY }
        loadJob = null
        load()
    }

    private fun load() {
        if (loadJob?.isActive == true) return // evita duas chamadas com toques repetidos
        // viewModelScope: coroutines que morrem junto com o ViewModel (sem vazamento).
        loadJob = viewModelScope.launch { fetch(_searchedTerm.value) }
    }

    private suspend fun fetch(term: String) {
        _uiState.value = ShowListUiState.Loading
        _uiState.value = try {
            val shows = searchShows(term)
            if (shows.isEmpty()) {
                ShowListUiState.Empty
            } else {
                // Se o Top 10 ainda está carregando (abertura), espera um pouco para a tela
                // aparecer inteira de uma vez. Nas buscas seguintes ele já terminou: não espera nada.
                trendingJob?.takeIf { it.isActive }?.let { withTimeoutOrNull(EXTRAS_WAIT_MS) { it.join() } }
                ShowListUiState.Success(shows)
            }
        } catch (e: CancellationException) {
            throw e // cancelamento não é erro: precisa subir para a coroutine parar de verdade
        } catch (e: Exception) {
            ShowListUiState.Error(e.toErrorKind())
        }
    }

    companion object {
        const val DEFAULT_QUERY = "postman"
        const val SEARCH_DEBOUNCE_MS = 400L
        const val TRENDING_SIZE = 10
        const val EXTRAS_WAIT_MS = 2_000L
    }
}
