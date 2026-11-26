package com.felipe.tvshows

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.compose.ui.geometry.Rect
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.commit
import com.felipe.tvshows.presentation.common.LifecycleLogger
import com.felipe.tvshows.presentation.common.Navigator
import com.felipe.tvshows.presentation.detail.ShowDetailFragment
import com.felipe.tvshows.presentation.list.ShowListFragment

/**
 * A única Activity do app. Ela só hospeda os Fragments e faz a navegação entre eles.
 *
 * Ciclo de vida: cada callback é logado (Logcat, filtro "Lifecycle"). Na rotação a Activity
 * é destruída e recriada; o `savedInstanceState != null` indica uma recriação, e aí NÃO
 * adicionamos a lista de novo, porque o FragmentManager já restaura os Fragments sozinho.
 */
class MainActivity : FragmentActivity(), Navigator {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge() // desenha atrás da status bar; o Compose cuida dos espaçamentos
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(LifecycleLogger("MainActivity"))
        setContentView(R.layout.activity_main)

        if (savedInstanceState == null) {
            supportFragmentManager.commit {
                setReorderingAllowed(true)
                add(R.id.fragment_container, ShowListFragment(), TAG_LIST)
            }
        }
    }

    override fun openShowDetail(showId: Int, posterBounds: Rect?) {
        supportFragmentManager.commit {
            setReorderingAllowed(true)
            // Ida: sem animação de Fragment, quem anima é o pôster voando no Compose.
            // Volta (popEnter/popExit): a lista entra deslizando de leve, como no protótipo.
            setCustomAnimations(R.anim.none, R.anim.none, R.anim.slide_back_in, R.anim.fade_out)
            replace(R.id.fragment_container, ShowDetailFragment.newInstance(showId, posterBounds), TAG_DETAIL)
            addToBackStack(TAG_DETAIL) // o botão voltar desfaz esta transação
        }
    }

    private companion object {
        const val TAG_LIST = "list"
        const val TAG_DETAIL = "detail"
    }
}
