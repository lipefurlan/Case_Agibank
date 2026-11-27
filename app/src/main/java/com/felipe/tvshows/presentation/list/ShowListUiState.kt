package com.felipe.tvshows.presentation.list

import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.domain.model.Show

/**
 * Os 4 estados possíveis da lista. `sealed` = o compilador conhece todos os filhos,
 * então o `when` na tela é obrigado a tratar cada um (esquecer o Error vira erro de compilação).
 */
sealed interface ShowListUiState {
    data object Loading : ShowListUiState
    data class Success(val shows: List<Show>) : ShowListUiState
    data object Empty : ShowListUiState
    data class Error(val kind: ErrorKind) : ShowListUiState
}

/**
 * Seção "Explorar": o catálogo do TVmaze carregado aos poucos (rolagem infinita).
 * É independente da busca: a busca continua no topo, com no máximo 10 resultados.
 */
data class CatalogState(
    val shows: List<Show> = emptyList(),
    val loading: Boolean = false,
    val endReached: Boolean = false,
    val failed: Boolean = false,
)
