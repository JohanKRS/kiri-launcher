package io.github.johankrs.kiri.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewModelScope
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.RecentEdit
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One short-lived action, kept across configuration changes without saving any layout in a Bundle. */
internal class RecentEdits : ViewModel() {
    var current by mutableStateOf<RecentEdit?>(null)
        private set
    private var expiry: Job? = null

    fun offer(edit: RecentEdit?, timeout: Long) {
        if (edit == null) return
        expiry?.cancel()
        current = edit
        expiry = viewModelScope.launch {
            delay(timeout)
            current = null
        }
    }

    fun take(edit: RecentEdit): Boolean {
        if (current !== edit) return false
        expiry?.cancel()
        current = null
        return true
    }
}

@Composable
internal fun rememberRecentEdits(): RecentEdits {
    val owner = LocalActivity.current as? ViewModelStoreOwner
    return remember(owner) {
        if (owner == null) RecentEdits() else ViewModelProvider(owner)[RecentEdits::class.java]
    }
}

@Composable
internal fun rememberEditTimeout(): () -> Long {
    val manager = LocalAccessibilityManager.current
    // A user may change Android's time to take action while the launcher stays in memory.
    return remember(manager) {
        {
            manager?.calculateRecommendedTimeoutMillis(
                originalTimeoutMillis = 8_000L, containsText = true, containsControls = true,
            ) ?: 8_000L
        }
    }
}

@Composable
internal fun UndoPill(hidden: Boolean, undo: () -> Unit, modifier: Modifier = Modifier) {
    val colors = KiriTheme.colors
    val shape = RoundedCornerShape(24.dp)
    val action = stringResource(R.string.action_undo)
    Row(
        modifier.navigationBarsPadding().padding(16.dp).widthIn(max = 440.dp)
            .shadow(8.dp, shape).clip(shape).background(colors.surface)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .clickable(onClickLabel = action, role = Role.Button, onClick = undo)
            .heightIn(min = 54.dp).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BasicText(
            stringResource(if (hidden) R.string.recent_hidden else R.string.recent_removed),
            style = KiriType.body.copy(color = colors.onSurface),
            modifier = Modifier.weight(1f, fill = false),
        )
        BasicText(action, style = KiriType.value.copy(color = colors.accent))
    }
}
