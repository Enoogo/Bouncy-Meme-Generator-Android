package com.enoogo.bmg.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pure JVM checks for the compression planner: no bitmaps, no Android. */
class CompressionTest {

    private fun plan(
        canvasWidth: Int,
        canvasHeight: Int,
        vararg frames: Triple<Int, Int, Int>,
    ) = AnimationPlan(
        canvasWidth = canvasWidth,
        canvasHeight = canvasHeight,
        frames = frames.map { MotionFrame(it.first, it.second, it.third) },
    )

    @Test
    fun scalingShrinksTheCanvasAndEveryFrame() {
        val source = plan(400, 300, Triple(200, 150, 100), Triple(400, 300, 100))
        val scaled = source.scaledTo(50)
        assertEquals(200, scaled.canvasWidth)
        assertEquals(150, scaled.canvasHeight)
        assertEquals(listOf(100 to 75, 200 to 150), scaled.frames.map { it.width to it.height })
    }

    @Test
    fun scalingNeverExceedsTheCanvas() {
        val source = plan(3, 3, Triple(3, 3, 20))
        val scaled = source.scaledTo(CompressionSettings.MIN_SCALE)
        assertTrue(scaled.frames.all { it.width <= scaled.canvasWidth && it.height <= scaled.canvasHeight })
        assertTrue(scaled.canvasWidth >= 1 && scaled.canvasHeight >= 1)
    }

    @Test
    fun decimationKeepsTheCycleLength() {
        val source = plan(100, 100, Triple(100, 100, 20), Triple(90, 100, 20), Triple(80, 100, 20), Triple(70, 100, 20))
        val result = source.decimatedBy(2)
        assertEquals(2, result.frames.size)
        assertEquals(source.cycleMs, result.cycleMs)
        assertEquals(listOf(40, 40), result.frames.map { it.durationMs })
    }

    @Test
    fun decimationNeverLeavesASingleFrame() {
        val source = plan(100, 100, Triple(100, 100, 20), Triple(90, 100, 20))
        val result = source.decimatedBy(4)
        assertEquals(2, result.frames.size)
    }

    @Test
    fun mergingJoinsNeighboursWithTheSamePose() {
        val source = plan(
            100, 100,
            Triple(100, 50, 50), Triple(100, 50, 50), Triple(200, 100, 60),
        )
        val merged = source.withMergedFrames()
        assertEquals(2, merged.frames.size)
        assertEquals(100, merged.frames[0].durationMs)
        assertEquals(source.cycleMs, merged.cycleMs)
    }

    @Test
    fun originalSettingsLeaveThePlanUntouched() {
        val source = plan(400, 300, Triple(200, 150, 100), Triple(400, 300, 100))
        val result = source.compressedBy(CompressionSettings.ORIGINAL)
        assertSame(source, result)
    }

    @Test
    fun changedRectCoversOnlyTheDifference() {
        val prev = ByteArray(4 * 3)
        val next = prev.copyOf()
        next[1 * 4 + 1] = 5
        next[2 * 4 + 3] = 7
        val rect = changedRect(prev, next, 4, 3)!!
        assertEquals(1, rect.x)
        assertEquals(1, rect.y)
        assertEquals(3, rect.width)
        assertEquals(2, rect.height)
    }

    @Test
    fun changedRectIsNullWhenNothingMoved() {
        assertNull(changedRect(ByteArray(16), ByteArray(16), 4, 4))
    }

    @Test
    fun paletteTableFollowsTheRequestedColorCount() {
        val small = GifEncoder.Palette(IntArray(15), 15)
        assertEquals(16, small.tableSize)
        assertEquals(3, small.sizeBits)
        assertEquals(4, small.minCodeSize)

        val full = GifEncoder.Palette(IntArray(255), 255)
        assertEquals(256, full.tableSize)
        assertEquals(7, full.sizeBits)
        assertEquals(8, full.minCodeSize)
    }

    @Test
    fun targetCandidatesBeginWithTheUsersOwnSettings() {
        val base = CompressionSettings(targetKb = 500)
        val candidates = AutoCompressor.candidates(base)
        assertEquals(base.withoutTarget(), candidates.first())
        assertTrue(candidates.size <= 7)
        assertEquals(candidates.size, candidates.distinct().size)
    }

    @Test
    fun settingsAreNormalizedIntoTheirLegalRange() {
        val odd = CompressionSettings(scalePercent = 4, colorCount = 200, frameStep = 9, targetKb = 0).normalized()
        assertEquals(CompressionSettings.MIN_SCALE, odd.scalePercent)
        assertEquals(256, odd.colorCount)
        assertEquals(CompressionSettings.MAX_FRAME_STEP, odd.frameStep)
        assertNull(odd.targetKb)
    }
}
