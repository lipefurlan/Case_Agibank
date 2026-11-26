package com.felipe.tvshows

import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.fragment.app.commit
import com.felipe.tvshows.presentation.common.LifecycleLogger
import com.felipe.tvshows.presentation.list.ShowListFragment

/**
 * A única Activity do app. Ela só hospeda os Fragments e faz a navegação entre eles.
 *
 * Ciclo de vida: cada callback é logado (Logcat, filtro "Lifecycle"). Na rotação a Activity
 * é destruída e recriada; o `savedInstanceState != null` indica uma recriação, e aí NÃO
 * adicionamos a lista de novo, porque o FragmentManager já restaura os Fragments sozinho.
 */
class MainActivity : FragmentActivity() {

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

    private companion object {
        const val TAG_LIST = "list"
    }
}
