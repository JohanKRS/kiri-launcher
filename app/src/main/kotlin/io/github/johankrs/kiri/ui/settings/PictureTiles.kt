package io.github.johankrs.kiri.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.johankrs.kiri.ui.theme.KiriTheme
import io.github.johankrs.kiri.ui.theme.KiriType

private val TileShape = RoundedCornerShape(14.dp)
private val PillShape = RoundedCornerShape(22.dp)

/**
 * One picture, small and 16:9 like the screen it would cover, read by [load] once it is shown.
 * With the remote's focus it grows a little and gets a bright edge, and tells [onFocused]; a
 * [marked] one has a tick in its corner, and a [badge] is a word in the other corner ("Now").
 * [content] goes over it, such as what can be done with it.
 */
@Composable
fun PictureTile(
    key: Any,
    load: suspend () -> ImageBitmap?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    marked: Boolean = false,
    badge: String? = null,
    description: String? = null,
    onFocused: () -> Unit = {},
    content: @Composable BoxScope.() -> Unit = {},
) {
    val colors = KiriTheme.colors
    val loader by rememberUpdatedState(load)
    val picture by produceState<ImageBitmap?>(null, key) { value = loader() }
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val told by rememberUpdatedState(onFocused)
    LaunchedEffect(focused) { if (focused) told() }
    val grow by animateFloatAsState(if (focused) 1.05f else 1f, label = "pictureGrow")
    Box(
        modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .graphicsLayer {
                scaleX = grow
                scaleY = grow
            }
            .clip(TileShape)
            .background(colors.onSurface.copy(alpha = 0.08f))
            .then(
                when {
                    focused -> Modifier.border(3.dp, colors.onSurface, TileShape)
                    marked -> Modifier.border(3.dp, colors.accent, TileShape)
                    else -> Modifier
                },
            )
            .clickable(interactionSource = interaction, indication = null, role = Role.Image, onClick = onClick)
            .semantics {
                selected = marked
                if (description != null) contentDescription = description
            },
    ) {
        picture?.let {
            Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        }
        if (marked) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
            ) { GlyphIcon(Glyph.CHECK, colors.onAccent, Modifier.size(16.dp)) }
        }
        if (badge != null) {
            BasicText(
                text = badge,
                style = KiriType.caption.copy(color = Color.White),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        content()
    }
}

/** The first tile of a list of pictures: a plus and [label], to add more. Faint and passed over by the focus when not [enabled]. */
@Composable
fun AddPictureTile(label: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val colors = KiriTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val grow by animateFloatAsState(if (focused) 1.05f else 1f, label = "addGrow")
    Column(
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .graphicsLayer {
                scaleX = grow
                scaleY = grow
                alpha = if (enabled) 1f else 0.4f
            }
            .clip(TileShape)
            .background(colors.card)
            .then(if (focused) Modifier.border(3.dp, colors.onSurface, TileShape) else Modifier)
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        GlyphIcon(Glyph.PLUS, colors.onSurface, Modifier.size(28.dp))
        Spacer(Modifier.height(6.dp))
        BasicText(text = label, style = KiriType.body.copy(color = colors.onSurface))
    }
}

/**
 * A button of its own, filled with the accent when it is the one to press ([strong]). With the
 * remote's focus it grows a little and gets a bright edge, like a picture's tile: a shade alone
 * does not show on the accent.
 */
@Composable
fun PillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    strong: Boolean = true,
    enabled: Boolean = true,
) {
    val colors = KiriTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val grow by animateFloatAsState(if (focused) 1.05f else 1f, label = "pillGrow")
    val fill = when {
        !enabled -> colors.control
        strong -> colors.accent
        else -> colors.card
    }
    val ink = when {
        !enabled -> colors.onSurfaceMuted
        strong -> colors.onAccent
        else -> colors.onSurface
    }
    BasicText(
        text = text,
        style = KiriType.body.copy(color = ink, textAlign = TextAlign.Center),
        maxLines = 1,
        modifier = modifier
            .graphicsLayer {
                scaleX = grow
                scaleY = grow
            }
            .clip(PillShape)
            .background(fill)
            .then(if (focused) Modifier.border(3.dp, colors.onSurface, PillShape) else Modifier)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .heightIn(min = 44.dp)
            .padding(horizontal = 20.dp, vertical = 11.dp),
    )
}
