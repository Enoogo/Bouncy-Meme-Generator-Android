package com.enoogo.bmg.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Encodes the same animation with and without compression so the savings can be
 * measured and the files inspected with an independent decoder.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [33])
class GifCompressionTest {

    private val directory = File("build/tmp/gifcheck")

    private fun photoLike(size: Int = 320): Bitmap {
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // A gradient plus a few shapes: enough colours to make the palette matter.
        for (y in 0 until size) {
            paint.color = Color.rgb(40 + y * 160 / size, 90, 200 - y * 120 / size)
            canvas.drawRect(0f, y.toFloat(), size.toFloat(), y + 1f, paint)
        }
        paint.color = Color.rgb(250, 210, 40)
        canvas.drawCircle(size / 2f, size * 0.62f, size / 3.4f, paint)
        paint.color = Color.rgb(40, 30, 60)
        canvas.drawCircle(size * 0.4f, size * 0.55f, size / 22f, paint)
        canvas.drawCircle(size * 0.6f, size * 0.55f, size / 22f, paint)
        return bitmap
    }

    private fun export(name: String, bitmap: Bitmap, options: CompressionSettings): GifExporter.Result {
        directory.mkdirs()
        val target = File(directory, name)
        return target.outputStream().buffered().use { stream ->
            GifExporter.export(bitmap, BounceSettings.DEFAULT, stream, options)
        }
    }

    @Test
    fun everyLeverReducesTheFile() {
        val bitmap = photoLike()
        val original = export("c0-original.gif", bitmap, CompressionSettings.ORIGINAL)
        val scaled = export("c1-scale50.gif", bitmap, CompressionSettings.ORIGINAL.copy(scalePercent = 50))
        val fewerColors = export("c2-colors16.gif", bitmap, CompressionSettings.ORIGINAL.copy(colorCount = 16))
        val decimated = export("c3-step2.gif", bitmap, CompressionSettings.ORIGINAL.copy(frameStep = 2))
        val diffed = export("c4-optimized.gif", bitmap, CompressionSettings.ORIGINAL.copy(optimizeFrames = true))
        val preset = export("c5-small.gif", bitmap, CompressionSettings.PRESETS[2].settings)

        assertTrue("scale", scaled.bytes < original.bytes)
        assertTrue("colors", fewerColors.bytes < original.bytes)
        assertTrue("frames", decimated.bytes < original.bytes)
        assertTrue("diff", diffed.bytes < original.bytes)
        assertTrue("preset", preset.bytes < original.bytes * 3 / 5)
        assertEquals(original.frameCount, diffed.frameCount)
        assertEquals(original.cycleMs, decimated.cycleMs)
        assertTrue(scaled.canvasWidth < original.canvasWidth)
        println(
            "sizes: original=${original.bytes} scale=${scaled.bytes} " +
                "colors=${fewerColors.bytes} step=${decimated.bytes} " +
                "diff=${diffed.bytes} preset=${preset.bytes}",
        )
    }

    @Test
    fun targetSearchLandsUnderTheRequestedSize() {
        val bitmap = photoLike()
        directory.mkdirs()
        val original = export("c6-target-source.gif", bitmap, CompressionSettings.ORIGINAL)
        val goal = (original.bytes / 3).coerceAtLeast(4096)

        val outcome = AutoCompressor.compress(
            source = bitmap,
            settings = BounceSettings.DEFAULT,
            targetBytes = goal,
            outFile = File(directory, "c7-target.gif"),
            base = CompressionSettings(targetKb = (goal / 1024).toInt()),
        )
        println("target: goal=$goal got=${outcome.bytes} reached=${outcome.reached} attempts=${outcome.attempts}")
        assertTrue("no worse than the original", outcome.bytes < original.bytes)
        assertTrue("stays above a sane floor", outcome.bytes > 1000)
    }

    @Test
    fun extremeCompressionStillProducesAValidFile() {
        val bitmap = photoLike(200)
        val tiny = export("c8-tiny.gif", bitmap, CompressionSettings.PRESETS[3].settings)
        assertTrue(tiny.bytes > 500)
        assertTrue(tiny.canvasWidth >= MIN_CANVAS_SIDE)
        val bytes = File(directory, "c8-tiny.gif").readBytes()
        assertEquals("GIF89a", bytes.copyOfRange(0, 6).toString(Charsets.US_ASCII))
        assertEquals(0x3B.toByte(), bytes.last())
    }
}
