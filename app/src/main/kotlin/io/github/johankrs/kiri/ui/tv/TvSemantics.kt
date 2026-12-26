package io.github.johankrs.kiri.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsPropertyReceiver
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import io.github.johankrs.kiri.R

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
    val describe: SemanticsPropertyReceiver.() -> Unit = {
        contentDescription = name
        role = Role.Button
        selected = focused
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

internal fun Modifier.tvLayer(visible: Boolean): Modifier = if (visible) this else clearAndSetSemantics {}
