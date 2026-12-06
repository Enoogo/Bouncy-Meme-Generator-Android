package com.enoogo.bmg.core

import kotlin.math.max
import kotlin.math.roundToInt

/**
 * How hard the exporter squeezes the file.
 *
 * Every switch trades a little fidelity for bytes; the default instance is the
 * untouched single pass output of the desktop original.
 */
data class CompressionSettings(
    /** Output size as a percentage of the normal canvas. */
    val scalePercent: Int = 100,
    /** Entries in the global color table, one of [COLOR_CHOICES] (transparency included). */
    val colorCount: Int = 256,
    /** Keep one frame out of every [frameStep]; skipped delays are added to the kept one. */
    val frameStep: Int = 1,
    /** Write only the rectangle that changed between two frames. */
    val optimizeFrames: Boolean = false,
    /** Join neighbouring frames that ended up with an identical pose. */
    val mergeFrames: Boolean = false,
    /** When set, the exporter searches for settings that fit this many kibibytes. */
    val targetKb: Int? = null,
) {

    val isOriginal: Boolean
        get() = scalePercent >= 100 && colorCount >= 256 && frameStep <= 1 &&
            !optimizeFrames && !mergeFrames

    /** Palette entries without the transparent one, as [GifEncoder.buildPalette] expects. */
    val paletteColors: Int get() = colorCount.coerceIn(16, 256) - 1

    fun normalized(): CompressionSettings = copy(
        scalePercent = scalePercent.coerceIn(MIN_SCALE, 100),
        colorCount = COLOR_CHOICES.minByOrNull { kotlin.math.abs(it - colorCount) } ?: 256,
        frameStep = frameStep.coerceIn(1, MAX_FRAME_STEP),
        targetKb = targetKb?.takeIf { it > 0 },
    )

    /** Human readable summary used by the UI and by the export result line. */
    fun summary(): String = buildString {
        append("$scalePercent%")
        append(" · $colorCount 色")
        if (frameStep > 1) append(" · 1/$frameStep 帧")
        if (optimizeFrames) append(" · 逐帧优化")
    }

    companion object {
        const val MIN_SCALE = 20
        const val MAX_FRAME_STEP = 4
        val COLOR_CHOICES = intArrayOf(16, 32, 64, 128, 256).toList()

        /** Byte for byte the same output as the desktop version. */
        val ORIGINAL = CompressionSettings()

        val PRESETS = listOf(
            Preset("原画质", ORIGINAL),
            Preset("均衡", CompressionSettings(85, 128, 1, optimizeFrames = true, mergeFrames = true)),
            Preset("更小", CompressionSettings(70, 64, 2, optimizeFrames = true, mergeFrames = true)),
            Preset("最小", CompressionSettings(50, 32, 3, optimizeFrames = true, mergeFrames = true)),
        )

        /** Descending quality, used when hunting for a target size. */
        val LADDER = listOf(
            CompressionSettings(100, 256, 1, optimizeFrames = true, mergeFrames = true),
            CompressionSettings(85, 128, 1, optimizeFrames = true, mergeFrames = true),
            CompressionSettings(75, 128, 2, optimizeFrames = true, mergeFrames = true),
            CompressionSettings(65, 64, 2, optimizeFrames = true, mergeFrames = true),
            CompressionSettings(55, 64, 2, optimizeFrames = true, mergeFrames = true),
            CompressionSettings(45, 32, 3, optimizeFrames = true, mergeFrames = true),
            CompressionSettings(35, 32, 3, optimizeFrames = true, mergeFrames = true),
            CompressionSettings(28, 16, 3, optimizeFrames = true, mergeFrames = true),
        )

        /** The preset that matches [settings], or null when the user tuned it by hand. */
        fun presetOf(settings: CompressionSettings): Preset? =
            PRESETS.firstOrNull { it.settings.withoutTarget() == settings.withoutTarget() }
    }

    data class Preset(val label: String, val settings: CompressionSettings)
}

fun CompressionSettings.withoutTarget(): CompressionSettings = copy(targetKb = null)

/** A pixel rectangle, kept free of android.graphics so the planner stays testable. */
data class FrameRect(val x: Int, val y: Int, val width: Int, val height: Int) {
    val pixels: Long get() = width.toLong() * height
}

/**
 * Shrinks the canvas and drops frames. Applied to the plan rather than to the
 * source bitmap so the percentages stay exact and the source is only decoded once.
 */
fun AnimationPlan.compressedBy(settings: CompressionSettings): AnimationPlan {
    var plan = this
    if (settings.scalePercent < 100) plan = plan.scaledTo(settings.scalePercent)
    if (settings.mergeFrames) plan = plan.withMergedFrames()
    if (settings.frameStep > 1) plan = plan.decimatedBy(settings.frameStep)
    if (settings.mergeFrames) plan = plan.withMergedFrames()
    return plan
}

fun AnimationPlan.scaledTo(percent: Int): AnimationPlan {
    if (percent >= 100) return this
    val factor = percent.coerceIn(CompressionSettings.MIN_SCALE, 100) / 100.0
    fun dim(value: Int): Int = max(1, (value * factor).roundToInt())
    val newWidth = dim(canvasWidth)
    val newHeight = dim(canvasHeight)
    return copy(
        canvasWidth = newWidth,
        canvasHeight = newHeight,
        frames = frames.map { frame ->
            frame.copy(
                width = dim(frame.width).coerceAtMost(newWidth),
                height = dim(frame.height).coerceAtMost(newHeight),
            )
        },
    )
}

/** Keeps every [step]th frame, folding the skipped delays into the survivor. */
fun AnimationPlan.decimatedBy(step: Int): AnimationPlan {
    if (step <= 1) return this
    val result = ArrayList<MotionFrame>(frames.size / step + 2)
    var index = 0
    while (index < frames.size) {
        val end = minOf(index + step, frames.size)
        var duration = 0
        for (i in index until end) duration += frames[i].durationMs
        // The last frame of the group carries the whole interval, which keeps the
        // pose on screen until the moment the next group starts.
        result += frames[end - 1].copy(durationMs = duration)
        index = end
    }
    // A single frame cannot bounce; keep the original when the step is too coarse.
    return if (result.size < 2) this else copy(frames = result)
}

/** Joins neighbouring frames with the same pose, which happens after rounding or decimation. */
fun AnimationPlan.withMergedFrames(): AnimationPlan {
    if (frames.size < 2) return this
    val result = ArrayList<MotionFrame>(frames.size)
    for (frame in frames) {
        val last = result.lastOrNull()
        if (last != null && last.width == frame.width && last.height == frame.height) {
            result[result.size - 1] = last.copy(durationMs = last.durationMs + frame.durationMs)
        } else {
            result += frame
        }
    }
    return if (result.size == frames.size) this else copy(frames = result)
}

/**
 * Bounding box of the pixels that differ between the frame on screen and the next
 * one, or null when nothing changed.
 */
fun changedRect(previous: ByteArray, next: ByteArray, width: Int, height: Int): FrameRect? {
    var minX = width
    var maxX = -1
    var minY = height
    var maxY = -1
    for (y in 0 until height) {
        val row = y * width
        var first = -1
        var last = -1
        for (x in 0 until width) {
            if (previous[row + x] != next[row + x]) {
                if (first < 0) first = x
                last = x
            }
        }
        if (first >= 0) {
            if (y < minY) minY = y
            maxY = y
            if (first < minX) minX = first
            if (last > maxX) maxX = last
        }
    }
    if (maxY < 0) return null
    return FrameRect(minX, minY, maxX - minX + 1, maxY - minY + 1)
}
