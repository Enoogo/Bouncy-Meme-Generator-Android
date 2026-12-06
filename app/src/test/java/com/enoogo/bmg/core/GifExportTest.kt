package com.enoogo.bmg.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Runs the real GIF pipeline (Bitmap, Canvas, palette mapping, LZW, GIF89a writer)
 * on the JVM through Robolectric and leaves the result in build/tmp/gifcheck so the
 * file can be inspected with an independent decoder.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33])
class GifExportTest {

    private fun squareBitmap(size: Int = 240): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(230, 60, 90) }
        canvas.drawCircle(size / 2f, size / 2f, size / 3f, paint)
        paint.color = Color.rgb(60, 120, 220)
        canvas.drawRect(size * 0.2f, size * 0.2f, size * 0.45f, size * 0.45f, paint)
        return bitmap
    }

    @Test
    fun exportsALoopingGifWithTheExpectedGeometry() {
        val output = File("build/tmp/gifcheck")
        output.mkdirs()
        output.listFiles()?.forEach { it.delete() }

        val bitmap = squareBitmap()
        val settings = BounceSettings.DEFAULT
        val target = File(output, "default.gif")
        val plan = animationPlan(bitmap.width, bitmap.height, settings)
        val result = target.outputStream().use { stream -> GifExporter.export(bitmap, settings, stream) }

        assertTrue("file was written", target.length() > 500)
        assertEquals(plan.canvasWidth, result.canvasWidth)
        assertEquals(plan.canvasHeight, result.canvasHeight)
        assertEquals(plan.frames.size, result.frameCount)
        assertEquals(plan.cycleMs, result.cycleMs)

        val header = target.readBytes().copyOfRange(0, 6).toString(Charsets.US_ASCII)
        assertEquals("GIF89a", header)

        // A stretched variant to exercise px units and long timing.
        val wide = settings.copy(
            baseWidth = 120.0,
            baseHeight = 60.0,
            baseHeightUnit = DimensionUnit.PX,
            pressedWidth = 300.0,
            transitionFrames = 6,
            releaseMs = 200,
        )
        val wideFile = File(output, "wide.gif")
        wideFile.outputStream().use { stream -> GifExporter.export(bitmap, wide, stream) }
        assertTrue(wideFile.length() > 500)

        // Fully opaque source: no transparency in the output, still a valid file.
        val opaque = squareBitmap(160).let { source ->
            val copy = source.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(copy)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(source, 0f, 0f, Paint())
            copy
        }
        File(output, "opaque.gif").outputStream().use { stream ->
            GifExporter.export(opaque, BounceSettings.DEFAULT.copy(transitionFrames = 4), stream)
        }
        assertTrue(File(output, "opaque.gif").length() > 500)
        assertTrue(ApplicationProvider.getApplicationContext<android.content.Context>() != null)
    }

    @Test
    fun rejectsOversizedCanvases() {
        val settings = BounceSettings.DEFAULT.copy(
            baseWidth = 4000.0,
            baseWidthUnit = DimensionUnit.PX,
            baseHeight = 4000.0,
            baseHeightUnit = DimensionUnit.PX,
            transitionFrames = 60,
        )
        val bitmap = squareBitmap(64)
        val target = File("build/tmp/gifcheck/too-large.gif")
        target.parentFile?.mkdirs()
        val failure = runCatching {
            target.outputStream().use { stream -> GifExporter.export(bitmap, settings, stream) }
        }
        assertTrue(failure.isFailure)
    }
}
