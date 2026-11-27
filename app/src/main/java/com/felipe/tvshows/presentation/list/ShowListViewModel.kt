package com.felipe.tvshows.presentation.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.usecase.GetCatalogPageUseCase
import com.felipe.tvshows.domain.usecase.GetFavoriteShowsUseCase
import com.felipe.tvshows.domain.usecase.SearchShowsUseCase
import com.felipe.tvshows.util.toErrorKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
    private val getCatalogPage: GetCatalogPageUseCase,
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
     * Easter egg: o carrossel do topo mostra as séries favoritas do autor. É um fluxo separado
     * da lista principal; se falhar, fica vazio e a tela usa as séries da busca no carrossel.
     */
    private val _favorites = MutableStateFlow<List<Show>>(emptyList())
    val favorites: StateFlow<List<Show>> = _favorites.asStateFlow()

    /** Catálogo da seção "Explorar", página a página (veja [loadMoreCatalog]). */
    private val _catalog = MutableStateFlow(CatalogState())
    val catalog: StateFlow<CatalogState> = _catalog.asStateFlow()
    private var nextCatalogPage = 0

    private var loadJob: Job? = null

    init {
        load()
        loadMoreCatalog()
        viewModelScope.launch {
            _favorites.value = try {
                getFavoriteShows()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                emptyList()
            }
        }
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

    /**
     * Rolagem infinita: a tela chama quando o usuário chega perto do fim da lista.
     * Ignora chamadas repetidas enquanto uma página carrega ou depois do fim do catálogo.
     * Depois de uma falha, a próxima chamada (botão "Tentar de novo") tenta a mesma página.
     */
    fun loadMoreCatalog() {
        val current = _catalog.value
        if (current.loading || current.endReached) return
        _catalog.value = current.copy(loading = true, failed = false)
        viewModelScope.launch {
            _catalog.value = try {
                val page = getCatalogPage(nextCatalogPage)
                if (page == null) {
                    _catalog.value.copy(loading = false, endReached = true)
                } else {
                    nextCatalogPage++
                    val known = _catalog.value.shows.mapTo(HashSet()) { it.id }
                    _catalog.value.copy(loading = false, shows = _catalog.value.shows + page.filter { it.id !in known })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _catalog.value.copy(loading = false, failed = true)
            }
        }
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
            if (shows.isEmpty()) ShowListUiState.Empty else ShowListUiState.Success(shows)
        } catch (e: CancellationException) {
            throw e // cancelamento não é erro: precisa subir para a coroutine parar de verdade
        } catch (e: Exception) {
            ShowListUiState.Error(e.toErrorKind())
        }
    }

    companion object {
        const val DEFAULT_QUERY = "postman"
        const val SEARCH_DEBOUNCE_MS = 400L
    }
}
