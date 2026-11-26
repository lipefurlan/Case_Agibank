package com.felipe.tvshows.presentation.detail

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import com.felipe.tvshows.R
import com.felipe.tvshows.domain.model.StreamingOption
import com.felipe.tvshows.presentation.common.LifecycleLogger
import com.felipe.tvshows.presentation.common.Navigator
import com.felipe.tvshows.presentation.theme.SeriesTheme
import org.koin.androidx.viewmodel.ext.android.viewModel
import org.koin.core.parameter.parametersOf

/**
 * Tela 2 como Fragment. Recebe só o id da série nos `arguments` (um Bundle).
 * Por que não passar o objeto Show inteiro? Bundle é pequeno e precisa ser serializável;
 * com o id, o ViewModel pede a série ao repositório, que já a tem em memória.
 */
class ShowDetailFragment : Fragment() {

    private val showId: Int get() = requireArguments().getInt(ARG_SHOW_ID)

    // parametersOf(showId) entrega o id ao construtor do ViewModel (veja o viewModelModule).
    private val viewModel: ShowDetailViewModel by viewModel { parametersOf(showId) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(LifecycleLogger("ShowDetailFragment"))
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val start = requireArguments().getFloatArray(ARG_POSTER_BOUNDS)?.let { Rect(it[0], it[1], it[2], it[3]) }
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                SeriesTheme {
                    ShowDetailRoute(
                        viewModel = viewModel,
                        startBounds = start,
                        actions = DetailActions(
                            onBack = { requireActivity().onBackPressedDispatcher.onBackPressed() },
                            onOpenUrl = ::openInBrowser,
                            onOpenStreaming = ::openStreaming,
                            isAppInstalled = ::isAppInstalled,
                            // Parecidas: abre outro detalhe por cima (o voltar retorna a este).
                            onOpenShow = { id -> (requireActivity() as Navigator).openShowDetail(id, null) },
                        ),
                    )
                }
            }
        }
    }

    /** "Mais informações": abre a página do TVmaze no navegador (Intent implícita). */
    private fun openInBrowser(url: String) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE)
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(requireContext(), R.string.detail_no_browser, Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * "Assistir no streaming": tenta abrir o APP do serviço; se não tiver, abre no navegador.
     *
     * Apps como Netflix e Globoplay se registram para abrir os links do próprio site
     * (App Links). No Android 11+ a flag FLAG_ACTIVITY_REQUIRE_NON_BROWSER diz "só abra se
     * existir um app que não seja navegador". Se não existir, dá ActivityNotFoundException
     * e caímos no navegador. Antes do Android 11 o próprio sistema já escolhe o app, se houver.
     */
    private fun openStreaming(option: StreamingOption) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val appOnly = Intent(Intent.ACTION_VIEW, Uri.parse(option.url))
                .addCategory(Intent.CATEGORY_BROWSABLE)
                .addFlags(Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER)
            try {
                startActivity(appOnly)
                return
            } catch (e: ActivityNotFoundException) {
                // nenhum app instalado para esse link: segue para o navegador
            }
        }
        openInBrowser(option.url)
    }

    /**
     * Só para o texto da folha ("App instalado" / "Abre no navegador"). Compara quem abre o
     * link do serviço com quem abre um link qualquer: o que sobrar é um app que não é navegador.
     * O <queries> do manifest é o que deixa o app enxergar os outros apps no Android 11+.
     */
    private fun isAppInstalled(url: String): Boolean {
        val pm = requireContext().packageManager
        fun handlers(link: String) = pm.queryIntentActivities(
            Intent(Intent.ACTION_VIEW, Uri.parse(link)).addCategory(Intent.CATEGORY_BROWSABLE),
            0,
        ).map { it.activityInfo.packageName }.toSet()
        val browsers = handlers("https://example.com")
        return (handlers(url) - browsers).isNotEmpty()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        viewLifecycleOwner.lifecycle.addObserver(LifecycleLogger("ShowDetailFragment(view)"))
    }

    companion object {
        private const val ARG_SHOW_ID = "show_id"
        private const val ARG_POSTER_BOUNDS = "poster_bounds"

        /** Padrão "newInstance": o jeito seguro de criar Fragment com argumentos. */
        fun newInstance(showId: Int, posterBounds: Rect?) = ShowDetailFragment().apply {
            arguments = bundleOf(
                ARG_SHOW_ID to showId,
                ARG_POSTER_BOUNDS to posterBounds?.let { floatArrayOf(it.left, it.top, it.right, it.bottom) },
            )
        }
    }
}
