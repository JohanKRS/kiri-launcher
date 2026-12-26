package io.github.johankrs.kiri.ui.tv

import android.view.accessibility.AccessibilityManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.traversalIndex
import io.github.johankrs.kiri.R
import kotlinx.coroutines.flow.first

internal val LocalTvFocusReady = compositionLocalOf<State<Boolean>?> { null }

/**
 * A button already focused when its pane first becomes visible is a new node, not a
 * change of focus to Compose. TalkBack would settle on the pane title or the gear.
 * Give the pane a layout and the first visible frame of its entrance animation before
 * publishing focus. Read this state in semantics only. Selection, keys and drawing
 * remain immediate, and moving within a pane doesn't restart the effect.
 */
@Composable
internal fun rememberTvFocusReady(
    active: Boolean,
    pane: Any,
    index: Boolean,
    loading: Boolean,
    homeVisible: () -> Boolean,
): State<Boolean>? {
    if (!active) return null
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(AccessibilityManager::class.java) }
    val ready = remember(pane, index, loading) {
        if (manager?.isTouchExplorationEnabled == true) mutableStateOf(false) else null
    } ?: return null
    LaunchedEffect(ready, homeVisible) {
        // During a cold start the whole composition still fades in behind the window.
        // Android ignores focus events for nodes that are not visible to the user yet.
        snapshotFlow(homeVisible).first { it }
        repeat(2) { withFrameNanos { } }
        ready.value = true
    }
    return ready
}

/**
 * Kiri owns physical focus on the root, then routes keys itself. A selected button alone
 * changes checked state on Android TV but leaves TalkBack on the previous control. Expose
 * the current virtual focus as well, so Compose emits TYPE_VIEW_FOCUSED on each move.
 * Other buttons still expose their actions without offering unsupported input focus.
 */
internal fun SemanticsPropertyReceiver.tvSelection(current: Boolean, ready: State<Boolean>?) {
    selected = current
    if (current && ready?.value != false) focused = true
}

/** The root still owns physical DPAD focus. Accessibility actions go through the very same handlers. */
@Composable
internal fun Modifier.tvAction(
    name: String,
    focused: Boolean,
    open: (() -> Unit)?,
    more: (() -> Unit)? = null,
    state: String? = null,
    includeChildren: Boolean = false,
): Modifier {
    if (open == null) return this
    val openLabel = stringResource(R.string.tv_a11y_open)
    val moreLabel = stringResource(R.string.tv_a11y_more)
    val description = when {
        focused && state != null -> stringResource(R.string.tv_a11y_selected_state, state)
        focused -> stringResource(R.string.tv_a11y_selected)
        else -> state
    }
    val ready = LocalTvFocusReady.current
    val describe: SemanticsPropertyReceiver.() -> Unit = {
        contentDescription = name
        role = Role.Button
        tvSelection(focused, ready)
        if (description != null) stateDescription = description
        onClick(label = openLabel) { open(); true }
        if (more != null) onLongClick(label = moreLabel) { more(); true }
    }
    // The Android accessibility bridge creates extra nodes for a role and a description when
    // a tile has children. Expose a single named button, even with its visible label enabled.
    // Widgets keep their children because prices and times are useful information in their own right.
    return if (includeChildren) semantics(mergeDescendants = true, properties = describe)
    else clearAndSetSemantics(describe)
}

@Composable
internal fun Modifier.tvTile(
    item: TvShown,
    focused: Boolean,
    onHome: Boolean?,
    action: ((Boolean) -> Unit)?,
): Modifier {
    if (action == null) return this
    val name = when {
        item.app != null -> item.name + ", " + stringResource(R.string.tv_kind_app)
        item.input != null -> stringResource(R.string.tv_kind_input, item.name)
        else -> item.name
    }
    val state = if (onHome == true) stringResource(R.string.tv_a11y_on_home) else null
    return tvAction(name, focused, { action(false) }, if (item.item != null) ({ action(true) }) else null, state)
}

/** Start reading at the apps, as on the remote. A fixed group preserves row order when the
 * selection moves, unlike promoting each newly selected button to the start of the list. */
internal fun Modifier.tvAppGroup(): Modifier = semantics {
    isTraversalGroup = true
    traversalIndex = -1f
}

internal fun Modifier.tvLayer(visible: Boolean): Modifier = if (visible) this else clearAndSetSemantics {}
