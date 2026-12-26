package io.github.johankrs.kiri.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.AppEntry
import io.github.johankrs.kiri.core.LocalSearch
import io.github.johankrs.kiri.data.AppRepository
import io.github.johankrs.kiri.ui.settings.Glyph
import io.github.johankrs.kiri.ui.settings.GlyphIcon
import io.github.johankrs.kiri.ui.settings.SearchField
import io.github.johankrs.kiri.ui.settings.SectionTitle
import io.github.johankrs.kiri.ui.settings.SettingsScaffold
import io.github.johankrs.kiri.ui.settings.groupPiece
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType

/** A light, scrollable entry point. No keyboard, text input or search index on cold start. */
@Composable
internal fun SearchLink(onSearch: (() -> Unit)?, modifier: Modifier = Modifier, overWallpaper: Boolean = false) {
    val colors = KiriTheme.colors
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
            .background(if (overWallpaper) colors.surface.copy(alpha = 0.91f) else colors.control)
            .then(if (onSearch == null) Modifier else Modifier.clickable(role = Role.Button, onClick = onSearch))
            .heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        GlyphIcon(Glyph.SEARCH, colors.onSurfaceMuted, Modifier.size(21.dp))
        BasicText(stringResource(R.string.search_title), style = KiriType.body.copy(color = colors.onSurface))
    }
}

internal class SettingLink(val destination: Screen, val title: String, keywords: String) {
    private val folded = LocalSearch.fold("$title $keywords")
    fun matches(terms: List<String>): Boolean = terms.all(folded::contains)
}

/** Only destinations available on this device. Keywords are never sent to a provider or logged. */
internal fun settingLinks(tv: Boolean, text: (Int) -> String): List<SettingLink> = buildList {
    fun link(screen: Screen, title: Int, synonyms: String) {
        add(SettingLink(screen, text(title), synonyms))
    }
    link(Screen.HIDDEN_APPS, R.string.settings_hidden_apps, "ocultos ocultar escondidos esconder mostrar hidden hide unhide")
    link(Screen.BACKUP, R.string.settings_backup, "backup copia seguranca arquivo exportar importar restaurar restore automatico automatic")
    if (tv) {
        link(Screen.TV_SCREEN_SETTINGS, R.string.settings_tv_screen, "tv carrossel foco banners wallpaper fundo desfoque widgets zoom")
        link(Screen.TV_READING, R.string.tv_reading, "foco zoom contraste margem textos nomes letras overscan size contrast")
        link(Screen.TV_HOME_BUTTON, R.string.tv_home_title, "home botao inicio padrao acessibilidade accessibility")
        link(Screen.TV_ALBUM, R.string.pictures_title, "imagens fotos fundo wallpaper photos pictures")
        link(Screen.TV_VIDEO, R.string.video_title, "video clipe fundo wallpaper")
        link(Screen.APP_ICON_SETTINGS, R.string.settings_app_banner, "editar nome capa banner arte rename")
    } else {
        link(Screen.DRAWER_LOOK_SETTINGS, R.string.settings_drawer_look, "desfoque desfocar opacidade transparencia blur glass tint gaveta")
        link(Screen.WALLPAPER_SETTINGS, R.string.settings_wallpaper, "fundo fotos papel de parede wallpaper background imagens")
        link(Screen.HOME_GRID_SETTINGS, R.string.settings_home, "grade colunas linhas margem tamanho espacamento home layout grid icons")
        link(
            Screen.DRAWER_GRID_SETTINGS, R.string.settings_drawer,
            "${text(R.string.grid_show_search_bar)} ${text(R.string.grid_search_gap)} ${text(R.string.search_title)} " +
                "grade colunas margem tamanho espacamento lista drawer grid apps " +
                "ocultar esconder pesquisa search bar hide show spacing gap",
        )
        link(Screen.GESTURE_SETTINGS, R.string.settings_gestures, "atalhos toques deslizar bloquear tela notificacoes gestures swipe lock")
        link(Screen.ICON_LOOK_SETTINGS, R.string.settings_icons, "icones estilo forma vidro sombra bordas icon shape")
        link(Screen.APP_ICON_SETTINGS, R.string.settings_app_icon, "nome icone pacote editar renomear rename packs")
        link(Screen.TYPOGRAPHY_SETTINGS, R.string.settings_typography, "fonte tamanho letra nomes texto font text labels")
        link(Screen.FOLDER_SETTINGS, R.string.settings_folders, "pastas grupo folder")
        link(Screen.WIDGETS, R.string.widgets_title, "relogio mercado cotacoes widgets clock market")
        link(Screen.CHOOSE_APPS, R.string.choose_apps, "varios adicionar favoritos lote home add multiple")
    }
    link(Screen.GLASS_COLOR_SETTINGS, R.string.glass_color, "cor dos vidros transparencia claridade glass colour color")
    link(Screen.MOTION_SETTINGS, R.string.settings_motion, "animacoes movimento velocidade transicao desempenho speed motion animation")
}

@Composable
internal fun LauncherSearchScreen(
    apps: List<AppEntry>,
    repository: AppRepository,
    tv: Boolean,
    query: MutableState<String>,
    position: LazyListState,
    onBack: () -> Unit,
    onLaunch: (AppEntry) -> Unit,
    onSetting: (Screen) -> Unit,
) {
    val colors = KiriTheme.colors
    val context = LocalContext.current
    val config = LocalConfiguration.current
    val links = remember(config, tv) { settingLinks(tv) { context.getString(it) } }
    val index = remember(apps) { LocalSearch.Apps(apps) }
    val value = query.value
    val settings = remember(links, value) {
        val terms = LocalSearch.words(value)
        if (terms.isEmpty()) emptyList() else links.filter { it.matches(terms) }
    }
    val results = remember(index, value) { if (value.isBlank()) apps else index.matching(value) }
    val focus = remember { FocusRequester() }
    SettingsScaffold(stringResource(R.string.search_local), onBack) {
        SearchField(
            value, { query.value = it; position.requestScrollToItem(0) },
            stringResource(R.string.search_hint), Modifier.fillMaxWidth().focusRequester(focus),
        )
        LaunchedEffect(Unit) {
            if (value.isEmpty() || tv) {
                withFrameNanos { }
                focus.requestFocus()
            }
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f).imePadding(), state = position) {
            if (settings.isNotEmpty()) {
                item(key = "settings") { SectionTitle(stringResource(R.string.search_settings)) }
                itemsIndexed(settings, key = { _, link -> link.destination.name }) { i, link ->
                    Row(
                        modifier = Modifier.fillMaxWidth().groupPiece(i == 0, i == settings.lastIndex)
                            .clickable(role = Role.Button) { onSetting(link.destination) }
                            .heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BasicText(link.title, style = KiriType.body.copy(color = colors.onSurface), modifier = Modifier.weight(1f))
                        GlyphIcon(Glyph.FORWARD, colors.onSurfaceMuted)
                    }
                }
            }
            if (results.isNotEmpty()) {
                item(key = "apps") { SectionTitle(stringResource(R.string.search_apps)) }
                itemsIndexed(results, key = { _, app -> app.key }) { i, app ->
                    AppResult(
                        app, repository,
                        Modifier.fillMaxWidth().groupPiece(i == 0, i == results.lastIndex)
                            .clickable(role = Role.Button) { onLaunch(app) },
                    )
                }
            }
            if (results.isEmpty() && settings.isEmpty()) item {
                BasicText(
                    stringResource(R.string.search_empty),
                    style = KiriType.body.copy(color = colors.onSurface),
                    modifier = Modifier.padding(16.dp),
                )
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}
