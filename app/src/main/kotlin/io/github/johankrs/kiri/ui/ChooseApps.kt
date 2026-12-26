package io.github.johankrs.kiri.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.AppEntry
import io.github.johankrs.kiri.core.LocalSearch
import io.github.johankrs.kiri.core.layout.HomeLayout
import io.github.johankrs.kiri.data.AppRepository
import io.github.johankrs.kiri.ui.settings.SearchField
import io.github.johankrs.kiri.ui.settings.SettingsScaffold
import io.github.johankrs.kiri.ui.settings.groupPiece
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType

/** Select in placement order, including across searches. An app in a folder is already at home. */
@Composable
internal fun ChooseAppsScreen(
    apps: List<AppEntry>,
    home: HomeLayout,
    repository: AppRepository,
    onBack: () -> Unit,
    onAdd: (List<String>) -> Unit,
) {
    val colors = KiriTheme.colors
    val eligible = remember(apps, home) {
        val present = home.appKeys
        apps.filter { it.key !in present }
    }
    val index = remember(eligible) { LocalSearch.Apps(eligible) }
    val keys = remember(eligible) { eligible.mapTo(HashSet()) { it.key } }
    var selected by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val chosen = remember(keys, selected) { selected.filter { it in keys } }
    var query by rememberSaveable { mutableStateOf("") }
    val results = remember(index, query) { if (query.isBlank()) eligible else index.matching(query) }
    val state = rememberLazyListState()
    var adding by remember { mutableStateOf(false) }
    var previous by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(query) {
        if (previous != query) state.scrollToItem(0)
        previous = query
    }
    SettingsScaffold(title = stringResource(R.string.choose_apps), onBack = onBack) {
        SearchField(query, { query = it }, stringResource(R.string.choose_apps_search), Modifier.fillMaxWidth())
        Spacer(Modifier.height(10.dp))
        LazyColumn(state = state, modifier = Modifier.fillMaxWidth().weight(1f)) {
            item(key = "hint") {
                val hint = when {
                    eligible.isEmpty() -> R.string.choose_apps_none
                    results.isEmpty() -> R.string.search_empty
                    else -> R.string.choose_apps_hint
                }
                BasicText(
                    stringResource(hint), style = KiriType.caption.copy(color = colors.onSurfaceMuted),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                )
            }
            itemsIndexed(results, key = { _, app -> app.key }) { i, app ->
                val order = chosen.indexOf(app.key)
                val selectedNow = order >= 0
                AppResult(
                    app, repository,
                    Modifier.fillMaxWidth().groupPiece(i == 0, i == results.lastIndex)
                        .toggleable(selectedNow, enabled = !adding, role = Role.Checkbox) {
                            selected = ArrayList(chosen).apply { if (it) add(app.key) else remove(app.key) }
                        }
                        .semantics { if (selectedNow) stateDescription = (order + 1).toString() },
                ) {
                    Box(
                        Modifier.size(32.dp).background(if (selectedNow) colors.accent else colors.control, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selectedNow) BasicText((order + 1).toString(), style = KiriType.value.copy(color = colors.onAccent))
                    }
                }
            }
        }
        val enabled = chosen.isNotEmpty() && !adding
        Box(
            Modifier.imePadding().padding(vertical = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(if (enabled) colors.accent else colors.control)
                .clickable(enabled = enabled, role = Role.Button) {
                    if (!adding) {
                        adding = true
                        onAdd(chosen)
                    }
                }
                .heightIn(min = 52.dp).padding(10.dp),
            contentAlignment = Alignment.Center,
        ) {
            val label = if (chosen.isEmpty()) stringResource(R.string.action_add_to_home)
                else stringResource(R.string.choose_apps_done, chosen.size)
            BasicText(label, style = KiriType.value.copy(color = if (enabled) colors.onAccent else colors.onSurfaceMuted))
        }
    }
}

@Composable
internal fun AppResult(
    app: AppEntry,
    repository: AppRepository,
    modifier: Modifier,
    end: @Composable () -> Unit = {},
) {
    val colors = KiriTheme.colors
    Row(
        modifier = modifier.heightIn(min = 62.dp).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        AppIcon(app, repository, 40.dp)
        Column(Modifier.weight(1f)) {
            BasicText(app.label, style = KiriType.body.copy(color = colors.onSurface))
            if (app.renamed) BasicText(app.ownLabel, style = KiriType.caption.copy(color = colors.onSurfaceMuted))
        }
        end()
    }
}
