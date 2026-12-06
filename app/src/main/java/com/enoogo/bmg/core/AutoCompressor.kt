package com.enoogo.bmg.core

import android.graphics.Bitmap
import java.io.File

/**
 * Finds the best looking settings that still fit a requested file size.
 *
 * The ladder is walked from the current quality downwards; the first result that
 * fits wins, so a target that is already met costs a single extra encode. Every
 * rung is a real encode of the real animation - no size estimate is involved,
 * because GIF compression depends far too much on the actual motion for that.
 */
object AutoCompressor {

    data class Outcome(
        val file: File,
        val settings: CompressionSettings,
        val result: GifExporter.Result,
        val bytes: Long,
        val reached: Boolean,
        val attempts: Int,
    )

    /** Rough ordering only used to skip rungs that are better than the user asked for. */
    private fun quality(settings: CompressionSettings): Int =
        settings.scalePercent * 100 -
            (256 - settings.colorCount) / 2 -
            (settings.frameStep - 1) * 60

    fun candidates(base: CompressionSettings, limit: Int = 7): List<CompressionSettings> {
        val ceiling = quality(base)
        val list = LinkedHashSet<CompressionSettings>()
        // The user's own settings come first: if they already fit, nothing is touched.
        list += base.withoutTarget()
        for (rung in CompressionSettings.LADDER) {
            if (quality(rung) <= ceiling) list += rung.copy(targetKb = base.targetKb)
        }
        return list.sortedByDescending { quality(it) }.take(limit)
    }

    fun compress(
        source: Bitmap,
        settings: BounceSettings,
        targetBytes: Long,
        outFile: File,
        base: CompressionSettings,
        onFrame: ((done: Int, total: Int) -> Unit)? = null,
        onAttempt: ((done: Int, total: Int, settings: CompressionSettings, bytes: Long) -> Unit)? = null,
    ): Outcome {
        val options = candidates(base)
        var best = options.first()
        var bytes = 0L
        var attempt = 0
        var last: GifExporter.Result? = null
        for (option in options) {
            attempt++
            outFile.parentFile?.mkdirs()
            last = outFile.outputStream().buffered().use { output ->
                GifExporter.export(source, settings, output, option, onProgress = onFrame)
            }.also { bytes = outFile.length() }
            best = option
            onAttempt?.invoke(attempt, options.size, option, bytes)
            if (bytes <= targetBytes) {
                return Outcome(outFile, option, last!!, bytes, reached = true, attempts = attempt)
            }
        }
        return Outcome(outFile, best, last!!, bytes, reached = false, attempts = attempt)
    }
}
