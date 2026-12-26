package io.github.johankrs.kiri.review

import android.Manifest
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import io.github.johankrs.kiri.core.look.PicturePlace
import io.github.johankrs.kiri.core.look.PicturePlaceKind
import io.github.johankrs.kiri.data.DevicePicture
import io.github.johankrs.kiri.data.MediaPictures
import io.github.johankrs.kiri.data.PictureAccess
import io.github.johankrs.kiri.data.TvPictureSource
import io.github.johankrs.kiri.data.WallpaperSource
import io.github.johankrs.kiri.ui.settings.TvPictureScreen
import io.github.johankrs.kiri.ui.theme.KiriTheme
import java.io.File
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.annotation.LooperMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "pt-rBR-sw720dp-w1280dp-h720dp-land-television-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@LooperMode(LooperMode.Mode.PAUSED)
class TvPicturesTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun distinguishesSelectedFromAllAndDenied() {
        val pictures = MediaPictures(rule.activity)
        val permissions = shadowOf(rule.activity.application)
        val images = Manifest.permission.READ_MEDIA_IMAGES
        val chosen = Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        assertContentEquals(arrayOf(images, chosen), pictures.permissions)
        permissions.denyPermissions(images, chosen)
        assertEquals(PictureAccess.NONE, pictures.access())
        assertEquals(false, WallpaperSource.of(rule.activity).canRead())
        permissions.grantPermissions(chosen)
        assertEquals(PictureAccess.SELECTED, pictures.access())
        permissions.grantPermissions(images)
        assertEquals(PictureAccess.ALL, pictures.access())
        permissions.denyPermissions(images, chosen)
    }

    @Test fun removesRevokedPhotosAndMarksOnResume() {
        val source = object : TvPictureSource {
            var level = PictureAccess.SELECTED
            var files = listOf("Casa", "Parque", "Mar")
            var reads = 0
            override fun access() = level
            override val permissions = emptyArray<String>()
            override suspend fun list(limit: Int): List<DevicePicture> {
                reads++
                return files.map {
                    DevicePicture(Uri.parse("content://pictures/$it"), it, 0, PicturePlace("local", PicturePlaceKind.PICTURES))
                }
            }
            override suspend fun thumbnail(uri: Uri, width: Int, height: Int): ImageBitmap? = null
        }
        fun change(update: () -> Unit) {
            rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
            update()
            rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
            rule.waitForIdle()
        }
        rule.setContent {
            KiriTheme(dark = true) { TvPictureScreen({}, {}, {}, source) }
        }
        rule.onNodeWithText("Fotos permitidas").assertExists()
        rule.onNodeWithText("Alterar seleção").assertHasClickAction()
        rule.onNodeWithContentDescription("Casa").performClick()
        rule.onNodeWithContentDescription("Casa").assertIsSelected()
        assertEquals(1, source.reads)
        change { source.files = listOf("Mar") }
        rule.onNodeWithContentDescription("Casa").assertDoesNotExist()
        rule.onNodeWithContentDescription("Mar").assertExists()
        rule.onNodeWithText("Adicionar").assertIsNotEnabled()
        val folder = File(checkNotNull(System.getProperty("kiri.capturas"))).apply { mkdirs() }
        rule.runOnIdle { rule.activity.salvarQuadro(folder, "fotos-selecionadas") }
        change { source.level = PictureAccess.NONE }
        rule.onNodeWithContentDescription("Mar").assertDoesNotExist()
        rule.onNodeWithText("Deixar o Kiri ver as imagens").assertHasClickAction()
        assertEquals(2, source.reads)
    }
}
