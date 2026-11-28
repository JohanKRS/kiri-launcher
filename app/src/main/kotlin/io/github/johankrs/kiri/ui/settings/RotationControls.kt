package io.github.johankrs.kiri.ui.settings

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import io.github.johankrs.kiri.R
import io.github.johankrs.kiri.core.look.RotationFade
import io.github.johankrs.kiri.core.look.RotationLook
import io.github.johankrs.kiri.core.look.RotationOrder

/**
 * How the person's pictures take turns: how often, in which order and how one turns into the
 * next. Rows of the [SettingsGroup] they are in, on the TV as on a phone or tablet.
 */
@Composable
fun RotationControls(look: RotationLook, onChange: (RotationLook) -> Unit) {
    // A time is a number: minus and plus, from a minute to a week.
    StepperCard(
        label = stringResource(R.string.rotation_every),
        valueText = everyName(look.minutes),
        canDecrease = look.every > RotationLook.EVERY.first,
        canIncrease = look.every < RotationLook.EVERY.last,
        onDecrease = { onChange(look.withEvery(look.every - 1)) },
        onIncrease = { onChange(look.withEvery(look.every + 1)) },
        values = RotationLook.EVERY_MINUTES.map { everyName(it) },
        modifier = Modifier.fillMaxWidth(),
    )
    Named(
        label = stringResource(R.string.rotation_order),
        values = RotationOrder.entries,
        value = look.order,
        name = { orderName(it) },
        onPick = { onChange(look.copy(order = it)) },
    )
    Named(
        label = stringResource(R.string.rotation_fade),
        values = RotationFade.entries,
        value = look.fade,
        name = { fadeName(it) },
        onPick = { onChange(look.copy(fade = it)) },
    )
}

/** "15 min", "6 h", "2 days", "1 week". */
@Composable
fun everyName(minutes: Int): String = when {
    minutes < 60 -> stringResource(R.string.rotation_minutes, minutes)
    minutes < 1440 -> stringResource(R.string.rotation_hours, minutes / 60)
    minutes < 10080 -> pluralStringResource(R.plurals.rotation_days, minutes / 1440, minutes / 1440)
    else -> stringResource(R.string.rotation_week)
}

@Composable
private fun orderName(value: RotationOrder): String = stringResource(
    when (value) {
        RotationOrder.IN_TURN -> R.string.rotation_order_in_turn
        RotationOrder.SHUFFLED -> R.string.rotation_order_shuffled
    },
)

@Composable
private fun fadeName(value: RotationFade): String = stringResource(
    when (value) {
        RotationFade.NONE -> R.string.rotation_fade_none
        RotationFade.QUICK -> R.string.rotation_fade_quick
        RotationFade.SOFT -> R.string.rotation_fade_soft
        RotationFade.SLOW -> R.string.rotation_fade_slow
    },
)
