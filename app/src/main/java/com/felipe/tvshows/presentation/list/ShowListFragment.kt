package com.felipe.tvshows.presentation.list

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import com.felipe.tvshows.presentation.common.LifecycleLogger
import com.felipe.tvshows.presentation.common.Navigator
import com.felipe.tvshows.presentation.theme.SeriesTheme
import org.koin.androidx.viewmodel.ext.android.viewModel

/**
 * Tela 1 como Fragment. A UI é Compose, hospedada numa ComposeView.
 *
 * `by viewModel()` (Koin) cria o ViewModel uma vez e o guarda no ViewModelStore do Fragment.
 * Ao girar a tela este Fragment é recriado, mas recebe o MESMO ViewModel, com a lista pronta.
 * Ao abrir o detalhe ele vai para a back stack: a view é destruída (onDestroyView), mas o
 * Fragment e o ViewModel continuam, então voltar não refaz a chamada.
 */
class ShowListFragment : Fragment() {

    private val viewModel: ShowListViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(LifecycleLogger("ShowListFragment"))
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View =
        ComposeView(requireContext()).apply {
            // A composição vive enquanto a VIEW do Fragment vive (não o Fragment inteiro).
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                SeriesTheme {
                    ShowListRoute(
                        viewModel = viewModel,
                        onOpenShow = { show, bounds -> (requireActivity() as Navigator).openShowDetail(show.id, bounds) },
                    )
                }
            }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.lifecycle.addObserver(LifecycleLogger("ShowListFragment(view)"))
    }
}
