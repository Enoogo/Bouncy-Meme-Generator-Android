package com.enoogo.bmg.core

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the README artwork: the same demo picture is exported with every
 * compression option so the documented sizes are measurements, not estimates.
 *
 * Output lands in build/tmp/demo and is copied into docs/demo by tools/collect_demo.py.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33])
class DemoGifTest {

    private fun source(): Bitmap {
        val file = File("src/test/resources/demo-face.png")
        assertTrue("sample picture exists at ${file.absolutePath}", file.exists())
        return BitmapFactory.decodeFile(file.absolutePath)
    }

    @Test
    fun rendersTheReadmeDemos() {
        val output = File("build/tmp/demo")
        output.mkdirs()
        output.listFiles()?.forEach { it.delete() }

        val bitmap = source()
        val settings = BounceSettings.DEFAULT
        val variants = linkedMapOf(
            "original" to CompressionSettings.ORIGINAL,
            "optimize" to CompressionSettings(100, 256, 1, optimizeFrames = true, mergeFrames = true),
            "colors16" to CompressionSettings(100, 16, 1),
            "step2" to CompressionSettings(100, 256, 2),
            "half" to CompressionSettings(50, 256, 1),
            "balanced" to CompressionSettings.PRESETS[1].settings,
            "smaller" to CompressionSettings.PRESETS[2].settings,
            "tiny" to CompressionSettings.PRESETS[3].settings,
        )

        val rows = StringBuilder()
        variants.forEach { (name, compression) ->
            val file = File(output, "$name.gif")
            val result = file.outputStream().buffered().use { stream ->
                GifExporter.export(bitmap, settings, stream, compression)
            }
            rows.append(
                "DEMO\t$name\t${file.length()}\t${result.canvasWidth}x${result.canvasHeight}\t" +
                    "${result.frameCount}\t${result.cycleMs}\n",
            )
        }
        File(output, "sizes.tsv").writeText(rows.toString())
        println("DEMO " + rows.toString().replace("\n", " | "))
    }
}
