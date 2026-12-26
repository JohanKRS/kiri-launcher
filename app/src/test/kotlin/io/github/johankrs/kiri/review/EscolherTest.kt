package io.github.johankrs.kiri.review

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.lazy.rememberLazyListState
import io.github.johankrs.kiri.ui.LauncherSearchScreen
import io.github.johankrs.kiri.ui.Screen
import io.github.johankrs.kiri.ui.settingLinks
import io.github.johankrs.kiri.core.LocalSearch
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import io.github.johankrs.kiri.core.AppEntry
import io.github.johankrs.kiri.core.layout.GridSize
import io.github.johankrs.kiri.core.layout.HomeLayout
import io.github.johankrs.kiri.core.layout.ItemContent
import io.github.johankrs.kiri.data.AppRepository
import io.github.johankrs.kiri.ui.ChooseAppsScreen
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.kiriSheet
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-sw360dp-w360dp-h780dp-port-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class EscolherTest {
    @get:Rule val regra = createAndroidComposeRule<ComponentActivity>()
    private val pasta = File(checkNotNull(System.getProperty("kiri.capturas"))).apply { mkdirs() }
    private val apps = listOf(
        AppEntry("casa", "A", "Relógio"),
        AppEntry("cafe", "B", "Café da manhã", "Calendário"),
        AppEntry("livro", "C", "Livros"),
        AppEntry("musica", "D", "Música"),
    )

    @Test fun buscaExibeResultadosSeparadosComNomeOriginalEOpcaoCorreta() {
        val repo = AppRepository.of(regra.activity)
        val query = mutableStateOf("")
        val launched = mutableListOf<String>()
        val opened = mutableListOf<Screen>()
        val visible = apps.drop(1) + AppEntry("copy", "E", "Meu Backup")
        regra.setContent {
            KiriTheme(dark = false) {
                Box(Modifier.fillMaxSize().kiriSheet()) {
                    LauncherSearchScreen(
                        visible, repo, false, query, rememberLazyListState(),
                        {}, { launched += it.label }, { opened += it },
                    )
                }
            }
        }
        val field = regra.onNodeWithContentDescription("Nome ou palavra-chave")
        field.performTextReplacement("relogio")
        regra.onNodeWithText("Relógio").assertDoesNotExist()
        field.performTextReplacement("ocultos")
        regra.onNodeWithText(regra.activity.getString(io.github.johankrs.kiri.R.string.settings_hidden_apps)).performClick()
        field.performTextReplacement("desfoque")
        regra.onNodeWithText("Vidro e desfoque").performClick()
        field.performTextReplacement("backup")
        regra.onNodeWithText("CONFIGURAÇÕES").assertIsDisplayed()
        regra.onNodeWithText("APPS").assertIsDisplayed()
        regra.runOnIdle { regra.activity.salvarQuadro(pasta, "busca-local") }
        regra.onNodeWithText("Backup e restauração").performClick()
        regra.onNodeWithText("Meu Backup").performClick()
        field.performTextReplacement("calendario")
        regra.onNodeWithText("Café da manhã").performClick()
        field.performTextReplacement("cafe")
        regra.onNodeWithText("Café da manhã").assertExists()
        regra.waitForIdle()
        assertEquals(listOf("Meu Backup", "Café da manhã"), launched)
        assertEquals(listOf(Screen.HIDDEN_APPS, Screen.DRAWER_LOOK_SETTINGS, Screen.BACKUP), opened)
    }

    @Test fun aBuscaDosAjustesEncontraABarraDaGaveta() {
        val links = settingLinks(tv = false) { regra.activity.getString(it) }
        for (query in listOf("ocultar barra de busca", "espaço abaixo da busca", "hide search bar")) {
            assertEquals(listOf(Screen.DRAWER_GRID_SETTINGS),
                links.filter { it.matches(LocalSearch.words(query)) }.map { it.destination })
        }
    }

    @Test fun ajustesDeTvUsamSomenteDestinosCompativeis() {
        val links = settingLinks(tv = true) { regra.activity.getString(it) }
        fun find(query: String) = links.filter { it.matches(LocalSearch.words(query)) }.map { it.destination }
        assertEquals(listOf(Screen.TV_SCREEN_SETTINGS), find("desfoque"))
        assertEquals(listOf(Screen.TV_READING), find("margem"))
        assertEquals(emptyList<Screen>(), find("gaveta"))
        assertEquals(listOf(Screen.BACKUP), find("cópia"))
    }

    @Test fun escolherEmBuscasDiferentesMantemAOrdem() {
        val chosen = mutableListOf<String>()
        val home = HomeLayout().add(ItemContent.App(apps[0].key), GridSize(4, 6))
        val repo = AppRepository.of(regra.activity)
        regra.setContent {
            KiriTheme(dark = false) {
                Box(Modifier.fillMaxSize().kiriSheet()) {
                    ChooseAppsScreen(apps, home, repo, {}, { chosen.addAll(it) })
                }
            }
        }
        regra.onNodeWithText("Relógio").assertDoesNotExist()
        regra.onNodeWithText("Adicionar à tela inicial").assertIsNotEnabled()
        regra.onNodeWithText("Música").performClick()
        val busca = regra.onNodeWithContentDescription("Buscar apps pelo nome")
        busca.performTextReplacement("calendario")
        regra.onNodeWithText("Café da manhã").performClick()
        busca.performTextClearance()
        regra.waitForIdle()
        regra.runOnIdle { regra.activity.salvarQuadro(pasta, "escolher-apps") }
        regra.onNodeWithText("Adicionar (2)").assertIsEnabled().performClick()
        regra.waitForIdle()
        assertEquals(listOf(apps[3].key, apps[1].key), chosen)
    }
}
