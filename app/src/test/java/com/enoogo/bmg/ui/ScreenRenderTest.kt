package com.enoogo.bmg.ui

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.content.Intent
import android.os.Looper
import android.view.View
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.enoogo.bmg.data.PickerTarget
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Launches the real activity, loads a picture through the real ImageLoader and renders
 * the screen into a PNG, so the whole first-run path is exercised on the JVM.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xxhdpi")
class ScreenRenderTest {

    /**
     * Uses the same sample picture as the README demo, so the screenshots and the
     * exported GIF show the same artwork.
     */
    private fun writeSampleImage(): Uri {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val source = android.graphics.BitmapFactory.decodeFile("src/test/resources/demo-face.png")
        val bitmap = Bitmap.createScaledBitmap(source, 320, 320, true)
        val file = File(context.cacheDir, "sample.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return Uri.fromFile(file)
    }

    private fun capture(view: View, name: String, heightPx: Int = 2280) {
        val width = 1080
        val height = heightPx
        view.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY),
        )
        view.layout(0, 0, width, height)
        shadowOf(Looper.getMainLooper()).idle()
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val target = File("build/tmp/screenshots/$name.png")
        target.parentFile?.mkdirs()
        target.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("screenshot written", target.length() > 10_000)
    }

    @Test
    fun shareUriCoversTheCacheFolder() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val file = File(context.cacheDir, "gifs/shared.gif").apply {
            parentFile?.mkdirs()
            writeBytes(ByteArray(16))
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        assertTrue(uri.toString().contains("shared.gif"))
    }

    @Test
    fun launchesAndShowsTheEmptyState() {
        val controller = Robolectric.buildActivity(com.enoogo.bmg.MainActivity::class.java).setup()
        val activity = controller.get()
        val decor = activity.window.decorView
        capture(decor, "01-empty")
        assertTrue(decor.width > 0)
    }

    @Test
    fun loadsAnImageAndRendersTheEditor() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val viewModel = EditorViewModel(ApplicationProvider.getApplicationContext())
        viewModel.addImages(listOf(writeSampleImage()))
        val deadline = System.currentTimeMillis() + 10_000
        while (viewModel.tabs.isEmpty() && viewModel.error == null && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
            shadowOf(Looper.getMainLooper()).idle()
        }
        println("TABS=" + viewModel.tabs.size + " ERROR=" + viewModel.error)
        assertTrue("image loaded: " + viewModel.error, viewModel.tabs.size == 1)

        activity.setContent {
            BmgTheme {
                EditorScreen(
                    vm = viewModel,
                    onPickApp = {},
                    onPickAnyApp = {},
                    onPickFiles = {},
                    onPickFolder = {},
                )
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        capture(activity.window.decorView, "02-loaded")
        // A very tall viewport makes LazyColumn compose every parameter card, which
        // lets the layout be reviewed without a device.
        capture(activity.window.decorView, "03-tall", heightPx = 3800)
    }

    /** The picker sheet, rendered on its own because it lives in another window. */
    @Test
    fun rendersThePickerSheet() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        activity.setContent {
            BmgTheme {
                Surface {
                    PickerSheetContent(onPickApp = {}, onPickAnyApp = {}, onPickFiles = {})
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        capture(activity.window.decorView, "04-picker", heightPx = 1500)
    }

    /** All eleven parameters in one picture, for the README. */
    @Test
    fun rendersTheParameterList() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val viewModel = EditorViewModel(ApplicationProvider.getApplicationContext())
        viewModel.addImages(listOf(writeSampleImage()))
        val deadline = System.currentTimeMillis() + 10_000
        while (viewModel.tabs.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
            shadowOf(Looper.getMainLooper()).idle()
        }
        activity.setContent {
            BmgTheme {
                Surface {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        com.enoogo.bmg.core.ParamGroup.entries.forEach { group ->
                            ParamCard(viewModel, group)
                        }
                    }
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        capture(activity.window.decorView, "07-params", heightPx = 3700)
    }

    /** The compression card, expanded so every control can be reviewed. */
    @Test
    fun rendersTheCompressionCard() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val viewModel = EditorViewModel(ApplicationProvider.getApplicationContext())
        viewModel.addImages(listOf(writeSampleImage()))
        val deadline = System.currentTimeMillis() + 10_000
        while (viewModel.tabs.isEmpty() && System.currentTimeMillis() < deadline) {
            Thread.sleep(50)
            shadowOf(Looper.getMainLooper()).idle()
        }
        viewModel.updateCompression(com.enoogo.bmg.core.CompressionSettings.PRESETS[1].settings)
        activity.setContent {
            BmgTheme {
                Surface {
                    CompressCard(viewModel, startExpanded = true)
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        capture(activity.window.decorView, "06-compress", heightPx = 1700)
    }

    /** Same sheet with a couple of installed gallery apps, as on a real phone. */
    @Test
    fun rendersThePickerSheetWithInstalledApps() {
        val controller = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = controller.get()
        val apps = listOf(
            "Aves" to "#FFC400",
            "相册" to "#7C4DFF",
            "Google 相册" to "#34A853",
        ).map { (label, color) ->
            PickerTarget(
                label = label,
                icon = ColorDrawable(Color.parseColor(color)),
                intent = Intent(Intent.ACTION_GET_CONTENT).setType("image/*"),
            )
        }
        activity.setContent {
            BmgTheme {
                Surface {
                    PickerSheetContent(
                        onPickApp = {},
                        onPickAnyApp = {},
                        onPickFiles = {},
                        previewTargets = apps,
                    )
                }
            }
        }
        shadowOf(Looper.getMainLooper()).idle()
        capture(activity.window.decorView, "05-picker-apps", heightPx = 1500)
    }
}
