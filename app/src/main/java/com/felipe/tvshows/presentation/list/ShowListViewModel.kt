package com.felipe.tvshows.presentation.list

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.felipe.tvshows.domain.model.Show
import com.felipe.tvshows.domain.usecase.GetFavoriteShowsUseCase
import com.felipe.tvshows.domain.usecase.SearchShowsUseCase
import com.felipe.tvshows.util.toErrorKind
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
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
    val query: String = DEFAULT_QUERY,
) : ViewModel() {

    private val _uiState = MutableStateFlow<ShowListUiState>(ShowListUiState.Loading)
    val uiState: StateFlow<ShowListUiState> = _uiState.asStateFlow()

    /**
     * Easter egg: o leque do topo mostra as séries favoritas do autor. É um fluxo separado
     * da lista principal; se falhar, fica vazio e a tela usa as séries da busca no leque.
     */
    private val _favorites = MutableStateFlow<List<Show>>(emptyList())
    val favorites: StateFlow<List<Show>> = _favorites.asStateFlow()

    private var loadJob: Job? = null

    init {
        load()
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

    private fun load() {
        if (loadJob?.isActive == true) return // evita duas chamadas com toques repetidos
        // viewModelScope: coroutines que morrem junto com o ViewModel (sem vazamento).
        loadJob = viewModelScope.launch {
            _uiState.value = ShowListUiState.Loading
            _uiState.value = try {
                val shows = searchShows(query)
                if (shows.isEmpty()) ShowListUiState.Empty else ShowListUiState.Success(shows)
            } catch (e: CancellationException) {
                throw e // cancelamento não é erro: precisa subir para a coroutine parar de verdade
            } catch (e: Exception) {
                ShowListUiState.Error(e.toErrorKind())
            }
        }
    }

    companion object {
        const val DEFAULT_QUERY = "postman"
    }
}
