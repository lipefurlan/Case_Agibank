package com.felipe.tvshows.presentation.list

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.felipe.tvshows.domain.model.ErrorKind
import com.felipe.tvshows.presentation.theme.SeriesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Teste de UI da lista: desenha a tela de verdade (Compose) na JVM com Robolectric
 * e confere o que o usuário vê. É o equivalente a um teste de componente no Angular (TestBed).
 *
 * `application = Application::class` evita subir o Koin do TvShowsApp: aqui a tela recebe o
 * estado pronto, sem ViewModel. `qualifiers = "pt-rBR"` força os textos em português.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "pt-rBR")
class ShowListScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `erro de rede mostra a mensagem e o botao Tentar novamente chama o retry`() {
        var retries = 0
        // A tela tem animações infinitas (o ponto piscando). Com o relógio manual o teste
        // não fica esperando elas "terminarem".
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            SeriesTheme {
                ShowListScreen(
                    state = ShowListUiState.Error(ErrorKind.NETWORK),
                    query = "postman",
                    favorites = emptyList(),
                    onRetry = { retries++ },
                    onOpenShow = { _, _ -> },
                )
            }
        }
        composeRule.mainClock.advanceTimeBy(2_000)

        composeRule.onNodeWithText("SEM CONEXÃO").assertIsDisplayed()
        composeRule.onNodeWithText("Tentar novamente").performClick()
        composeRule.mainClock.advanceTimeBy(100)

        assertEquals(1, retries)
    }
}
