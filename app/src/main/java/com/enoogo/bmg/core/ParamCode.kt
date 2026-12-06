package com.enoogo.bmg.core

import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.math.BigInteger

/**
 * Port of the shareable parameter code of the desktop original.
 *
 * Codes are base36 encoded varint payloads; short codes ("0…") pack every dial within
 * two steps of its default. The format is byte compatible with q_bounce_gui.py, so a
 * code exported on the phone can be pasted into the desktop version and vice versa.
 */
object ParamCode {

    private const val ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyz"

    private class Slot(val key: String, val baseline: BigDecimal, val step: BigDecimal)

    private fun slot(key: String, baseline: String, step: String) =
        Slot(key, BigDecimal(baseline), BigDecimal(step))

    private val CODE_SLOTS = listOf(
        slot("base_width_px", "300", "1"),
        slot("pressed_height_percent", "49", "0.5"),
        slot("pressed_width_ratio", "2", "0.05"),
        slot("press_ms", "60", "10"),
        slot("release_ms", "90", "10"),
        slot("top_hold_ms", "160", "10"),
        slot("bottom_hold_ms", "170", "10"),
        slot("ease_start_percent", "10", "1"),
        slot("ease_end_percent", "14", "1"),
        slot("transition_frames", "3", "1"),
    )

    private val EXTENDED_SLOTS = CODE_SLOTS + listOf(
        slot("base_height", "100", "1"),
        slot("base_height_unit", "0", "1"),
        slot("base_width_percent", "0", "1"),
        slot("pressed_height_px", "0", "1"),
        slot("pressed_width_px", "0", "1"),
    )

    private val SHORT_LIMIT: BigInteger = BigInteger.valueOf(3).pow(CODE_SLOTS.size)

    fun encode(settings: BounceSettings): String {
        val payload = ByteArrayOutputStream()
        payload.write(1)
        var singleStep = 0
        var changes = 0
        val small = IntArray(EXTENDED_SLOTS.size)
        val values = slotValues(settings)
        for (i in EXTENDED_SLOTS.indices) {
            val entry = EXTENDED_SLOTS[i]
            val value = values[i] ?: continue
            val delta = value.subtract(entry.baseline)
            if (delta.signum() == 0) continue
            changes++
            val steps = exactDivide(delta, entry.step)
            if (steps != null) {
                val code = signedCode(steps)
                small[i] = code.toInt()
                writeVarint(payload, BigInteger.valueOf(i.toLong()).add(code.shiftLeft(4)))
                if (steps.abs() == BigInteger.ONE) {
                    singleStep = 1 + 2 * i + if (steps.signum() > 0) 1 else 0
                }
            } else {
                small[i] = 5
                payload.write(i)
                val milli = exactDivide(delta.multiply(BigDecimal(1000)), BigDecimal.ONE)
                if (milli != null) {
                    writeVarint(payload, signedCode(milli))
                } else {
                    payload.write(0)
                    writeDouble(payload, value.toDouble())
                }
            }
        }
        if (changes == 0 || (changes == 1 && singleStep != 0)) {
            return ALPHABET[singleStep].toString()
        }
        val sparse = base36(BigInteger(1, payload.toByteArray()))
        if (small.any { it > 4 } || small.drop(CODE_SLOTS.size).any { it != 0 }) {
            return sparse
        }
        val head = small.copyOf(CODE_SLOTS.size)
        val radix = if (head.max() < 3) 3 else 5
        var rank = BigInteger.ZERO
        for (i in head.indices.reversed()) {
            rank = rank.multiply(BigInteger.valueOf(radix.toLong())).add(BigInteger.valueOf(head[i].toLong()))
        }
        if (radix == 5) rank = rank.add(SHORT_LIMIT)
        val short = "0" + base36(rank)
        return if (short.length < sparse.length) short else sparse
    }

    fun decode(text: String): BounceSettings {
        val code = text.trim().lowercase()
        require(code.isNotEmpty() && code.length <= 128) { "参数码无效，请完整粘贴导出的字母和数字。" }
        require(code.all { it in ALPHABET }) { "参数码无效，请完整粘贴导出的字母和数字。" }
        val values = LinkedHashMap<String, BigDecimal>()
        CODE_SLOTS.forEach { values[it.key] = it.baseline }
        val number = BigInteger(code, 36)
        if (code.length > 1 && code[0] == '0') {
            var rest = number
            val radix = if (rest < SHORT_LIMIT) 3 else 5
            if (radix == 5) rest = rest.subtract(SHORT_LIMIT)
            val base = BigInteger.valueOf(radix.toLong())
            for (entry in CODE_SLOTS) {
                val parts = rest.divideAndRemainder(base)
                rest = parts[0]
                values[entry.key] = entry.baseline.add(
                    BigDecimal.valueOf(signedValue(parts[1].toInt()).toLong()).multiply(entry.step),
                )
            }
        } else if (number.signum() > 0 && number <= BigInteger.valueOf(2L * EXTENDED_SLOTS.size)) {
            val index = number.toInt().let { (it - 1) / 2 }
            val entry = EXTENDED_SLOTS[index]
            val sign = if (number.toInt() % 2 == 0) 1 else -1
            values[entry.key] = entry.baseline.add(entry.step.multiply(BigDecimal.valueOf(sign.toLong())))
        } else if (number.signum() != 0) {
            val data = normalize(number.toByteArray())
            var cursor = 0
            if (data.isEmpty() || data[0] != 1.toByte()) {
                throw IllegalArgumentException("参数码无效，请完整粘贴导出的字母和数字。")
            }
            cursor = 1
            fun nextByte(): Int? = if (cursor < data.size) data[cursor++].toInt() and 0xFF else null
            fun readVarint(): BigInteger {
                var result = BigInteger.ZERO
                var shift = 0
                while (shift <= 28) {
                    val byte = nextByte() ?: throw IllegalArgumentException("参数码无效，请完整粘贴导出的字母和数字。")
                    result = result.or(BigInteger.valueOf((byte and 127).toLong()).shiftLeft(shift))
                    if (byte < 128) return result
                    shift += 7
                }
                throw IllegalArgumentException("参数码无效，请完整粘贴导出的字母和数字。")
            }
            while (true) {
                val first = nextByte() ?: break
                val header = if (first < 128) {
                    BigInteger.valueOf(first.toLong())
                } else {
                    BigInteger.valueOf((first and 127).toLong()).add(readVarint().shiftLeft(7))
                }
                val index = header.mod(BigInteger.valueOf(16)).toInt()
                val steps = header.shiftRight(4)
                val entry = EXTENDED_SLOTS.getOrNull(index)
                    ?: throw IllegalArgumentException("参数码无效，请完整粘贴导出的字母和数字。")
                if (steps.signum() != 0) {
                    values[entry.key] = entry.baseline.add(
                        BigDecimal.valueOf(signedValue(steps.toInt()).toLong()).multiply(entry.step),
                    )
                } else {
                    val milli = readVarint()
                    if (milli.signum() != 0) {
                        values[entry.key] = entry.baseline.add(
                            BigDecimal.valueOf(signedValue(milli.toInt()).toLong(), 3),
                        )
                    } else {
                        var bits = 0L
                        for (n in 0 until 8) {
                            val byte = nextByte()
                                ?: throw IllegalArgumentException("参数码无效，请完整粘贴导出的字母和数字。")
                            bits = (bits shl 8) or byte.toLong()
                        }
                        values[entry.key] = BigDecimal.valueOf(java.lang.Double.longBitsToDouble(bits))
                    }
                }
            }
        }
        val settings = settingsFromValues(values)
        if (encode(settings) != code) {
            throw IllegalArgumentException("参数码无效，请完整粘贴导出的字母和数字。")
        }
        return settings
    }

    private fun slotValues(settings: BounceSettings): List<BigDecimal?> {
        val ratio = dec(settings.pressedWidth).divide(BigDecimal(100))
        return listOf(
            if (settings.baseWidthUnit == DimensionUnit.PX) dec(settings.baseWidth) else BigDecimal(300),
            if (settings.pressedHeightUnit == DimensionUnit.PERCENT) dec(settings.pressedHeight) else BigDecimal(49),
            if (settings.pressedWidthUnit == DimensionUnit.PERCENT) ratio else BigDecimal(2),
            BigDecimal(settings.pressMs),
            BigDecimal(settings.releaseMs),
            BigDecimal(settings.topHoldMs),
            BigDecimal(settings.bottomHoldMs),
            dec(settings.easeStartPercent),
            dec(settings.easeEndPercent),
            BigDecimal(settings.transitionFrames),
            dec(settings.baseHeight),
            BigDecimal(if (settings.baseHeightUnit == DimensionUnit.PX) 1 else 0),
            if (settings.baseWidthUnit == DimensionUnit.PERCENT) dec(settings.baseWidth) else BigDecimal.ZERO,
            if (settings.pressedHeightUnit == DimensionUnit.PX) dec(settings.pressedHeight) else BigDecimal.ZERO,
            if (settings.pressedWidthUnit == DimensionUnit.PX) dec(settings.pressedWidth) else BigDecimal.ZERO,
        )
    }

    private fun settingsFromValues(values: Map<String, BigDecimal>): BounceSettings {
        fun number(key: String): Double? = values[key]?.toDouble()

        val baseWidthPercent = number("base_width_percent")
        val baseHeightUnit = values["base_height_unit"]?.toInt() ?: 0
        if (baseHeightUnit != 0 && baseHeightUnit != 1) {
            throw IllegalArgumentException("参数码无效，请完整粘贴导出的字母和数字。")
        }
        val pressedHeightPx = number("pressed_height_px")
        val pressedWidthPx = number("pressed_width_px")
        val ratio = number("pressed_width_ratio") ?: 2.0

        val settings = BounceSettings(
            baseWidth = if (baseWidthPercent != null && baseWidthPercent != 0.0) {
                baseWidthPercent
            } else {
                number("base_width_px") ?: 300.0
            },
            baseWidthUnit = if (baseWidthPercent != null && baseWidthPercent != 0.0) {
                DimensionUnit.PERCENT
            } else {
                DimensionUnit.PX
            },
            baseHeight = number("base_height") ?: 100.0,
            baseHeightUnit = if (baseHeightUnit == 1) DimensionUnit.PX else DimensionUnit.PERCENT,
            pressedHeight = if (pressedHeightPx != null && pressedHeightPx != 0.0) {
                pressedHeightPx
            } else {
                number("pressed_height_percent") ?: 49.0
            },
            pressedHeightUnit = if (pressedHeightPx != null && pressedHeightPx != 0.0) {
                DimensionUnit.PX
            } else {
                DimensionUnit.PERCENT
            },
            pressedWidth = if (pressedWidthPx != null && pressedWidthPx != 0.0) {
                pressedWidthPx
            } else {
                ratio * 100.0
            },
            pressedWidthUnit = if (pressedWidthPx != null && pressedWidthPx != 0.0) {
                DimensionUnit.PX
            } else {
                DimensionUnit.PERCENT
            },
            pressMs = (number("press_ms") ?: 60.0).toInt(),
            releaseMs = (number("release_ms") ?: 90.0).toInt(),
            topHoldMs = (number("top_hold_ms") ?: 160.0).toInt(),
            bottomHoldMs = (number("bottom_hold_ms") ?: 170.0).toInt(),
            easeStartPercent = number("ease_start_percent") ?: 10.0,
            easeEndPercent = number("ease_end_percent") ?: 14.0,
            transitionFrames = (number("transition_frames") ?: 3.0).toInt(),
        )
        settings.validate()?.let { throw IllegalArgumentException(it) }
        // The original rejects fractional values for integer fields.
        for (spec in Params.SPECS) {
            val unit = settings.unitOf(spec.key) ?: DimensionUnit.PERCENT
            val value = settings.value(spec.key)
            val mustBeInteger = spec.key in Params.INTEGER_KEYS ||
                (spec.kind == UnitKind.PERCENT_OR_PX && unit == DimensionUnit.PX)
            if (mustBeInteger && value != Math.floor(value)) {
                throw IllegalArgumentException("${spec.label}需要填写整数。")
            }
        }
        return settings
    }

    private fun dec(value: Double): BigDecimal = BigDecimal.valueOf(value)

    private fun normalize(bytes: ByteArray): ByteArray {
        var start = 0
        while (start < bytes.size - 1 && bytes[start] == 0.toByte()) start++
        return if (start == 0) bytes else bytes.copyOfRange(start, bytes.size)
    }

    private fun exactDivide(dividend: BigDecimal, divisor: BigDecimal): BigInteger? = try {
        dividend.divide(divisor).toBigIntegerExact()
    } catch (error: ArithmeticException) {
        null
    }

    private fun signedCode(delta: BigInteger): BigInteger {
        if (delta.signum() >= 0) return delta.shiftLeft(1)
        return delta.abs().shiftLeft(1).subtract(BigInteger.ONE)
    }

    private fun signedValue(code: Int): Int = if (code % 2 == 0) code / 2 else -(code / 2 + 1)

    private fun writeVarint(out: ByteArrayOutputStream, value: BigInteger) {
        var rest = value
        val base = BigInteger.valueOf(128)
        while (rest >= base) {
            val parts = rest.divideAndRemainder(base)
            out.write(parts[1].toInt() + 128)
            rest = parts[0]
        }
        out.write(rest.toInt())
    }

    private fun writeDouble(out: ByteArrayOutputStream, value: Double) {
        val bits = java.lang.Double.doubleToLongBits(value)
        for (shift in 56 downTo 0 step 8) {
            out.write(((bits ushr shift) and 0xFF).toInt())
        }
    }

    private fun base36(value: BigInteger): String {
        if (value.signum() == 0) return "0"
        val base = BigInteger.valueOf(36)
        var rest = value
        val digits = StringBuilder()
        while (rest.signum() != 0) {
            val parts = rest.divideAndRemainder(base)
            digits.append(ALPHABET[parts[1].toInt()])
            rest = parts[0]
        }
        return digits.reverse().toString()
    }
}
