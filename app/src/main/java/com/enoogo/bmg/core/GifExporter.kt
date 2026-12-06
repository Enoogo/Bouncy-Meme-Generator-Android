package com.enoogo.bmg.core

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import java.io.OutputStream
import kotlin.math.max
import kotlin.math.min

/**
 * Renders the bounce animation of a single bitmap and writes it as a looping GIF.
 *
 * Frames are drawn bottom-center inside the canvas: the pose always touches the
 * bottom edge while squash and stretch change its width and height.
 */
object GifExporter {

    data class Result(
        val canvasWidth: Int,
        val canvasHeight: Int,
        val cycleMs: Int,
        val frameCount: Int,
        val bytes: Long,
    )

    class TooLargeException(message: String) : Exception(message)

    fun export(
        source: Bitmap,
        settings: BounceSettings,
        output: OutputStream,
        compression: CompressionSettings = CompressionSettings.ORIGINAL,
        onProgress: ((done: Int, total: Int) -> Unit)? = null,
    ): Result {
        val plan = animationPlan(source.width, source.height, settings)
            .compressedBy(compression.normalized())
        if (plan.canvasWidth > MAX_CANVAS_SIDE || plan.canvasHeight > MAX_CANVAS_SIDE) {
            throw TooLargeException("动图尺寸过大，请降低输出宽度或过渡帧数。")
        }
        if (plan.totalPixels > MAX_TOTAL_PIXELS || plan.canvasPixels > MAX_CANVAS_PIXELS) {
            throw TooLargeException("动图尺寸过大，请降低输出宽度或过渡帧数。")
        }
        if (plan.canvasWidth < MIN_CANVAS_SIDE || plan.canvasHeight < MIN_CANVAS_SIDE) {
            throw TooLargeException("压缩后只剩下 ${plan.canvasWidth} × ${plan.canvasHeight} 像素，请调高缩放比例。")
        }

        // Quantize from a small sample of the source, mirroring the original's 384px
        // thumbnail, then remap every frame with nearest-color lookup.
        val sample = thumbnail(source, 384)
        val samplePixels = IntArray(sample.width * sample.height)
        sample.getPixels(samplePixels, 0, sample.width, 0, 0, sample.width, sample.height)
        val palette = GifEncoder.buildPalette(samplePixels, compression.normalized().paletteColors)
        if (sample !== source) sample.recycle()

        val framePixels = try {
            IntArray(plan.canvasWidth * plan.canvasHeight)
        } catch (error: OutOfMemoryError) {
            throw TooLargeException("手机内存不足，请降低输出宽度或过渡帧数。")
        }
        // Pre-shrinking the source once keeps the per-frame scaling close to 1:1,
        // which avoids the soft look of scaling a large bitmap down eight times.
        val widest = plan.frames.maxOfOrNull { it.width } ?: plan.canvasWidth
        val drawing: Bitmap = if (widest < source.width) {
            Bitmap.createScaledBitmap(
                source,
                widest.coerceAtLeast(1),
                max(1, (source.height.toDouble() * widest / source.width).toInt()),
                true,
            )
        } else {
            source
        }
        val canvasBitmap = Bitmap.createBitmap(plan.canvasWidth, plan.canvasHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(canvasBitmap)
        val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
        val counter = longArrayOf(0L)
        val counting = CountingOutputStream(output) { counter[0] = it }

        var current = -1
        try {
            GifEncoder.write(
                out = counting,
                width = plan.canvasWidth,
                height = plan.canvasHeight,
                palette = palette,
                frameCount = plan.frames.size,
                durationMs = { plan.frames[it].durationMs },
                pixels = { index ->
                    if (current != index) {
                        val frame = plan.frames[index]
                        canvas.drawColor(0, android.graphics.PorterDuff.Mode.CLEAR)
                        val left = (plan.canvasWidth - frame.width) / 2
                        val top = plan.canvasHeight - frame.height
                        canvas.drawBitmap(
                            drawing,
                            null,
                            Rect(left, top, left + frame.width, top + frame.height),
                            paint,
                        )
                        canvasBitmap.getPixels(
                            framePixels, 0, plan.canvasWidth, 0, 0,
                            plan.canvasWidth, plan.canvasHeight,
                        )
                        current = index
                        onProgress?.invoke(index + 1, plan.frames.size)
                    }
                    framePixels
                },
                optimizeFrames = compression.normalized().optimizeFrames,
            )
        } finally {
            canvasBitmap.recycle()
            if (drawing !== source) drawing.recycle()
        }
        return Result(
            canvasWidth = plan.canvasWidth,
            canvasHeight = plan.canvasHeight,
            cycleMs = plan.cycleMs,
            frameCount = plan.frames.size,
            bytes = counter[0],
        )
    }

    private fun thumbnail(source: Bitmap, maxSide: Int): Bitmap {
        val longest = max(source.width, source.height)
        if (longest <= maxSide) return source
        val scale = maxSide.toFloat() / longest
        return Bitmap.createScaledBitmap(
            source,
            max(1, (source.width * scale).toInt()),
            max(1, (source.height * scale).toInt()),
            true,
        )
    }

    private class CountingOutputStream(
        private val delegate: OutputStream,
        private val onCount: (Long) -> Unit,
    ) : OutputStream() {
        private var count = 0L

        override fun write(b: Int) {
            delegate.write(b)
            count++
            onCount(count)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            delegate.write(b, off, len)
            count += len
            onCount(count)
        }

        override fun flush() = delegate.flush()

        override fun close() = delegate.flush()
    }
}

/** Below this the GIF is more artifact than animation. */
const val MIN_CANVAS_SIDE = 8

/** Fit a canvas of [contentWidth] x [contentHeight] in the given box, keeping the ratio. */
fun fitScale(contentWidth: Int, contentHeight: Int, boxWidth: Float, boxHeight: Float): Float {
    if (contentWidth <= 0 || contentHeight <= 0) return 1f
    return min(boxWidth / contentWidth, boxHeight / contentHeight)
}
