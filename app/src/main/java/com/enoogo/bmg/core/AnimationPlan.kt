package com.enoogo.bmg.core

import kotlin.math.max
import kotlin.math.min

/** One rendered pose of the animation. */
data class MotionFrame(val width: Int, val height: Int, val durationMs: Int)

/** Canvas size plus the ordered frame list, bottom-aligned inside the canvas. */
data class AnimationPlan(
    val canvasWidth: Int,
    val canvasHeight: Int,
    val frames: List<MotionFrame>,
) {
    val cycleMs: Int get() = frames.sumOf { it.durationMs }
    val totalPixels: Long get() = canvasWidth.toLong() * canvasHeight * frames.size
    val canvasPixels: Long get() = canvasWidth.toLong() * canvasHeight
}

/**
 * Python's round() rounds halves to even, so the port uses Math.rint to stay
 * pixel identical with the desktop version.
 */
fun pyRound(value: Double): Int = Math.rint(value).toInt()

const val MIN_FRAME_MS = 20
const val MAX_CANVAS_SIDE = 65535
const val MAX_TOTAL_PIXELS = 120_000_000L

/** Phones are tighter on memory than desktops, so a single frame is capped as well. */
const val MAX_CANVAS_PIXELS = 16_000_000L

/**
 * Port of eased_progress(): cubic acceleration and deceleration that meet the
 * constant-speed middle with the same slope.
 */
fun easedProgress(time: Double, startDistance: Double, endDistance: Double): Double {
    val speed = 1 + 2 * (startDistance + endDistance)
    val startTime = 3 * startDistance / speed
    val endTime = 3 * endDistance / speed
    if (startTime > 0 && time < startTime) {
        return startDistance * Math.pow(time / startTime, 3.0)
    }
    if (endTime > 0 && time > 1 - endTime) {
        return 1 - endDistance * Math.pow((1 - time) / endTime, 3.0)
    }
    return min(1.0, max(0.0, startDistance + speed * (time - startTime)))
}

/** Port of animation_plan(). */
fun animationPlan(sourceWidth: Int, sourceHeight: Int, settings: BounceSettings): AnimationPlan {
    require(sourceWidth > 0 && sourceHeight > 0) { "图片尺寸无效。" }
    val shape = settings.resolve(sourceWidth, sourceHeight)
    val baseWidth = shape.baseWidth
    val baseHeight = shape.baseHeight
    val wideWidth = shape.pressedWidth
    val lowHeight = shape.pressedHeight
    val startDistance = settings.easeStartPercent / 100.0
    val endDistance = settings.easeEndPercent / 100.0
    val frames = ArrayList<MotionFrame>()

    data class Phase(val descending: Boolean, val durationMs: Int, val holdMs: Int)

    for (phase in listOf(
        Phase(true, settings.pressMs, settings.topHoldMs),
        Phase(false, settings.releaseMs, settings.bottomHoldMs),
    )) {
        val hold = phase.holdMs
        if (hold > 0) {
            // The held pose:舒张 at the top of the loop, 压缩 at the bottom.
            frames += if (phase.descending) {
                MotionFrame(baseWidth, baseHeight, hold)
            } else {
                MotionFrame(wideWidth, lowHeight, hold)
            }
        }
        val count = min(settings.transitionFrames, phase.durationMs / MIN_FRAME_MS)
        for (index in 0 until count) {
            // Midpoint samples sit between the two held poses; a phase without a hold
            // shows its endpoint in the first motion frame.
            val sample = (index + if (hold > 0) 0.5 else 0.0) / count
            var progress = easedProgress(sample, startDistance, endDistance)
            if (!phase.descending) progress = 1 - progress
            val width = pyRound(baseWidth + (wideWidth - baseWidth) * progress)
            val height = baseHeight - pyRound((baseHeight - lowHeight) * progress)
            val startMs = pyRound(index * phase.durationMs / (10.0 * count)) * 10
            val endMs = pyRound((index + 1) * phase.durationMs / (10.0 * count)) * 10
            frames += MotionFrame(width, height, (endMs - startMs).coerceAtLeast(10))
        }
    }
    return AnimationPlan(
        canvasWidth = max(baseWidth, wideWidth),
        canvasHeight = max(baseHeight, lowHeight),
        frames = frames,
    )
}
