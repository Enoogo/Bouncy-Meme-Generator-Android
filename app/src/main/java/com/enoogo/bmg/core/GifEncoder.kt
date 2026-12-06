package com.enoogo.bmg.core

import java.io.BufferedOutputStream
import java.io.OutputStream
import kotlin.math.max

/**
 * A small, dependency free GIF89a writer.
 *
 * Every frame is written full-canvas with a global color table, one transparent
 * index and disposal method 2 (restore to background). That is the same shape the
 * desktop original produces through Pillow, so the resulting files look identical
 * in browsers, chat apps and image viewers.
 */
object GifEncoder {

    /** Alpha below this value becomes transparent, matching the original threshold. */
    const val ALPHA_THRESHOLD = 128

    private const val TRANSPARENT_INDEX = 255
    private const val PALETTE_SIZE = 256

    /**
     * Builds a global color table with median cut quantization over the given ARGB
     * pixels. Pixels below [ALPHA_THRESHOLD] are ignored, index 255 stays透明.
     */
    fun buildPalette(pixels: IntArray, maxColors: Int = TRANSPARENT_INDEX): Palette {
        val samplers = ArrayList<Int>(minOf(pixels.size, 1 shl 16))
        val step = max(1, pixels.size / (1 shl 16))
        var i = 0
        while (i < pixels.size) {
            val argb = pixels[i]
            if ((argb ushr 24) >= ALPHA_THRESHOLD) samplers.add(argb and 0xFFFFFF)
            i += step
        }
        if (samplers.isEmpty()) {
            // Fully transparent image: a single black entry keeps the file valid.
            return Palette(intArrayOf(0), 1)
        }
        val colors = medianCut(samplers.toIntArray(), maxColors)
        return Palette(colors, colors.size)
    }

    private fun medianCut(colors: IntArray, maxColors: Int): IntArray {
        if (colors.size <= maxColors) {
            return colors.distinct().toIntArray().let { unique ->
                if (unique.size <= maxColors) unique else unique.take(maxColors).toIntArray()
            }
        }
        class Box(val from: Int, val to: Int) {
            var rMin = 255; var rMax = 0
            var gMin = 255; var gMax = 0
            var bMin = 255; var bMax = 0

            fun measure() {
                for (i in from until to) {
                    val c = colors[i]
                    val r = (c shr 16) and 0xFF
                    val g = (c shr 8) and 0xFF
                    val b = c and 0xFF
                    if (r < rMin) rMin = r
                    if (r > rMax) rMax = r
                    if (g < gMin) gMin = g
                    if (g > gMax) gMax = g
                    if (b < bMin) bMin = b
                    if (b > bMax) bMax = b
                }
            }

            val count: Int get() = to - from
            val volume: Long get() = (rMax - rMin + 1).toLong() * (gMax - gMin + 1) * (bMax - bMin + 1)
            val score: Double get() = count.toDouble() * max(max(rMax - rMin, gMax - gMin), bMax - bMin)
        }

        val boxes = ArrayList<Box>()
        boxes.add(Box(0, colors.size).also { it.measure() })
        while (boxes.size < maxColors) {
            var target = -1
            var best = 0.0
            for ((index, box) in boxes.withIndex()) {
                if (box.count < 2) continue
                if (box.rMax == box.rMin && box.gMax == box.gMin && box.bMax == box.bMin) continue
                val score = box.score
                if (score > best) {
                    best = score
                    target = index
                }
            }
            if (target < 0) break
            val box = boxes[target]
            val rRange = box.rMax - box.rMin
            val gRange = box.gMax - box.gMin
            val bRange = box.bMax - box.bMin
            val shift = when {
                rRange >= gRange && rRange >= bRange -> 16
                gRange >= bRange -> 8
                else -> 0
            }
            val slice = colors.copyOfRange(box.from, box.to)
            sortByChannel(slice, shift)
            System.arraycopy(slice, 0, colors, box.from, slice.size)
            val mid = box.from + box.count / 2
            val left = Box(box.from, mid).also { it.measure() }
            val right = Box(mid, box.to).also { it.measure() }
            boxes[target] = left
            boxes.add(right)
        }
        val palette = IntArray(boxes.size)
        for ((index, box) in boxes.withIndex()) {
            var r = 0L; var g = 0L; var b = 0L
            for (i in box.from until box.to) {
                val c = colors[i]
                r += (c shr 16) and 0xFF
                g += (c shr 8) and 0xFF
                b += c and 0xFF
            }
            val n = max(1, box.count)
            palette[index] = (((r / n).toInt() and 0xFF) shl 16) or
                (((g / n).toInt() and 0xFF) shl 8) or
                ((b / n).toInt() and 0xFF)
        }
        return palette
    }

    /** Counting sort of one channel, which is both exact and linear in the box size. */
    private fun sortByChannel(values: IntArray, shift: Int) {
        val counts = IntArray(256)
        for (value in values) counts[(value shr shift) and 0xFF]++
        val starts = IntArray(256)
        var total = 0
        for (channel in 0 until 256) {
            starts[channel] = total
            total += counts[channel]
        }
        val sorted = IntArray(values.size)
        for (value in values) {
            val channel = (value shr shift) and 0xFF
            sorted[starts[channel]] = value
            starts[channel]++
        }
        System.arraycopy(sorted, 0, values, 0, values.size)
    }

    /** Global color table plus the transparent index used for background pixels. */
    class Palette(val colors: IntArray, val transparentIndex: Int) {

        /** Entries actually written: a power of two that still holds the transparent index. */
        val tableSize: Int

        /** Size field of the packed global color table byte. */
        val sizeBits: Int

        /** LZW minimum code size, 2..8. Fewer colors mean shorter codes and a smaller file. */
        val minCodeSize: Int

        init {
            var size = 2
            while (size < colors.size + 1) size = size shl 1
            tableSize = size.coerceAtMost(PALETTE_SIZE)
            sizeBits = Integer.numberOfTrailingZeros(tableSize) - 1
            minCodeSize = max(2, Integer.numberOfTrailingZeros(tableSize))
        }

        private val cache = IntArray(1 shl 15) { -1 }

        fun indexOf(argb: Int): Int {
            if ((argb ushr 24) < ALPHA_THRESHOLD) return transparentIndex
            val r = (argb shr 16) and 0xFF
            val g = (argb shr 8) and 0xFF
            val b = argb and 0xFF
            val key = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
            val cached = cache[key]
            if (cached >= 0) return cached
            var best = 0
            var bestDistance = Int.MAX_VALUE
            for (i in colors.indices) {
                val c = colors[i]
                val dr = r - ((c shr 16) and 0xFF)
                val dg = g - ((c shr 8) and 0xFF)
                val db = b - (c and 0xFF)
                val distance = dr * dr + dg * dg + db * db
                if (distance < bestDistance) {
                    bestDistance = distance
                    best = i
                    if (distance == 0) break
                }
            }
            cache[key] = best
            return best
        }
    }

    /**
     * Writes a complete GIF89a stream.
     *
     * Frames arrive as full-canvas ARGB arrays and are quantized on the fly.
     *
     * With [optimizeFrames] a frame only stores the rectangle it actually paints.
     * Every frame asks the viewer to clear that rectangle afterwards
     * (`disposal = 2`), so the next frame starts from an empty area and always
     * paints its own pose in full.
     *
     * A stricter difference - writing the unchanged pixels as transparent and
     * keeping the previous frame - cannot work here: GIF transparency means "do not
     * draw", so a pixel that has to *disappear* (the shrinking top edge of a
     * squashing picture) could never be erased. Clearing the rectangle instead is
     * what makes the transparent background correct frame after frame.
     */
    fun write(
        out: OutputStream,
        width: Int,
        height: Int,
        palette: Palette,
        frameCount: Int,
        durationMs: (index: Int) -> Int,
        pixels: (index: Int) -> IntArray,
        loopCount: Int = 0,
        optimizeFrames: Boolean = false,
    ) {
        val stream = BufferedOutputStream(out, 1 shl 16)
        val transparent = palette.transparentIndex.toByte()
        stream.write("GIF89a".toByteArray(Charsets.US_ASCII))
        writeShort(stream, width)
        writeShort(stream, height)
        // Global color table, 8 bit color resolution, table size from the palette.
        stream.write(0x80 or 0x70 or palette.sizeBits)
        stream.write(palette.transparentIndex)
        stream.write(0x00) // pixel aspect ratio
        for (i in 0 until palette.tableSize) {
            val color = palette.colors.getOrElse(i) { 0 }
            stream.write((color shr 16) and 0xFF)
            stream.write((color shr 8) and 0xFF)
            stream.write(color and 0xFF)
        }
        // NETSCAPE2.0 looping extension
        stream.write(0x21)
        stream.write(0xFF)
        stream.write(0x0B)
        stream.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
        stream.write(0x03)
        stream.write(0x01)
        writeShort(stream, loopCount)
        stream.write(0x00)

        // What the viewer currently shows, as palette indices.
        val screen = if (optimizeFrames) ByteArray(width * height) { transparent } else null
        val full = FrameRect(0, 0, width, height)

        for (index in 0 until frameCount) {
            val frame = pixels(index)
            val indices = ByteArray(width * height)
            for (i in frame.indices) {
                indices[i] = palette.indexOf(frame[i]).toByte()
            }

            var rect = full
            var data = indices
            if (screen != null && index > 0) {
                val changed = changedRect(screen, indices, width, height)
                if (changed == null) {
                    // Nothing moved: one transparent pixel keeps the timing for free.
                    rect = FrameRect(0, 0, 1, 1)
                    data = byteArrayOf(transparent)
                } else if (changed.pixels < full.pixels * 9 / 10) {
                    rect = changed
                    data = extract(indices, width, changed)
                }
            }

            stream.write(0x21)
            stream.write(0xF9)
            stream.write(0x04)
            stream.write(0x09) // disposal = 2 (restore to background), transparency on
            writeShort(stream, max(1, (durationMs(index) + 5) / 10))
            stream.write(palette.transparentIndex)
            stream.write(0x00)

            stream.write(0x2C)
            writeShort(stream, rect.x)
            writeShort(stream, rect.y)
            writeShort(stream, rect.width)
            writeShort(stream, rect.height)
            stream.write(0x00) // no local color table, not interlaced

            LzwEncoder(stream, palette.minCodeSize).encode(data)

            if (screen != null) {
                // The next frame starts from a cleared rectangle, so it repaints.
                for (row in 0 until rect.height) {
                    val offset = (rect.y + row) * width + rect.x
                    java.util.Arrays.fill(screen, offset, offset + rect.width, transparent)
                }
            }
        }
        stream.write(0x3B)
        stream.flush()
    }

    /** Copies the pixels of [rect] out of a full-canvas index buffer. */
    private fun extract(indices: ByteArray, width: Int, rect: FrameRect): ByteArray {
        if (rect.x == 0 && rect.y == 0 && rect.width == width) {
            return indices.copyOf(rect.width * rect.height)
        }
        val out = ByteArray(rect.width * rect.height)
        for (row in 0 until rect.height) {
            System.arraycopy(indices, (rect.y + row) * width + rect.x, out, row * rect.width, rect.width)
        }
        return out
    }

    private fun writeShort(out: OutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value shr 8) and 0xFF)
    }

    /** LZW compressor with 8 bit minimum code size, as required by the GIF spec. */
    private class LzwEncoder(private val out: OutputStream, private val minCodeSize: Int) {
        private val block = ByteArray(255)
        private var blockLength = 0
        private var bitBuffer = 0
        private var bitCount = 0

        fun encode(indices: ByteArray) {
            val clearCode = 1 shl minCodeSize
            val eoiCode = clearCode + 1
            var codeSize = minCodeSize + 1
            var nextCode = eoiCode + 1
            val table = HashMap<Int, Int>(8192)
            out.write(minCodeSize)
            writeCode(clearCode, codeSize)
            var prefix = -1
            for (index in indices.indices) {
                val value = indices[index].toInt() and 0xFF
                if (prefix < 0) {
                    prefix = value
                    continue
                }
                val key = (prefix shl 8) or value
                val existing = table[key]
                if (existing != null) {
                    prefix = existing
                    continue
                }
                writeCode(prefix, codeSize)
                if (nextCode < 4096) {
                    table[key] = nextCode
                    nextCode++
                    // The decoder grows its code width one entry later than the encoder
                    // fills the table, so the switch happens at 2^codeSize + 1.
                    if (nextCode > (1 shl codeSize) && codeSize < 12) codeSize++
                } else {
                    writeCode(clearCode, codeSize)
                    table.clear()
                    codeSize = minCodeSize + 1
                    nextCode = eoiCode + 1
                }
                prefix = value
            }
            if (prefix >= 0) writeCode(prefix, codeSize)
            writeCode(eoiCode, codeSize)
            flushBits()
            if (blockLength > 0) {
                out.write(blockLength)
                out.write(block, 0, blockLength)
                blockLength = 0
            }
            out.write(0x00) // block terminator
        }

        private fun writeCode(code: Int, size: Int) {
            bitBuffer = bitBuffer or (code shl bitCount)
            bitCount += size
            while (bitCount >= 8) {
                emitByte(bitBuffer and 0xFF)
                bitBuffer = bitBuffer ushr 8
                bitCount -= 8
            }
        }

        private fun flushBits() {
            if (bitCount > 0) {
                emitByte(bitBuffer and 0xFF)
                bitBuffer = 0
                bitCount = 0
            }
        }

        private fun emitByte(value: Int) {
            block[blockLength] = value.toByte()
            blockLength++
            if (blockLength == 255) {
                out.write(255)
                out.write(block, 0, 255)
                blockLength = 0
            }
        }
    }
}
