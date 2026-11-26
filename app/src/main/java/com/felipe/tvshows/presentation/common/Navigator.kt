package com.felipe.tvshows.presentation.common

import androidx.compose.ui.geometry.Rect

/**
 * Contrato de navegação que a MainActivity implementa. Os Fragments não se conhecem:
 * a lista só diz "abra a série X" e a Activity decide como (transação de Fragment).
 */
interface Navigator {
    fun openShowDetail(showId: Int, posterBounds: Rect?)
}
