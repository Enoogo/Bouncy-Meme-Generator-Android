package com.enoogo.bmg.core

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/** Unit of the four shape parameters. */
enum class DimensionUnit(val label: String) {
    PERCENT("%"),
    PX("px");

    val opposite: DimensionUnit get() = if (this == PERCENT) PX else PERCENT
}

enum class UnitKind { PERCENT_OR_PX, PERCENT, MILLIS, FRAMES }

enum class ParamGroup(val title: String) {
    SHAPE("形变"),
    TIMING("节奏"),
    EASING("缓冲和流畅度")
}

/**
 * One adjustable parameter, mirroring the field definitions of the desktop original
 * (q_bounce_gui.py). [min]/[max]/[step] are the hard limits used by the text field,
 * [sliderMin]/[sliderMax] only bound the more comfortable slider range.
 */
data class ParamSpec(
    val key: String,
    val label: String,
    val group: ParamGroup,
    val kind: UnitKind,
    val min: Double,
    val max: Double,
    val step: Double,
    val sliderMin: Double,
    val sliderMax: Double,
    val pxMin: Double = 1.0,
    val pxMax: Double = 4096.0,
    val pxStep: Double = 1.0,
    val sliderPxMin: Double = 20.0,
    val sliderPxMax: Double = 2048.0,
) {
    val unitLabel: String
        get() = when (kind) {
            UnitKind.MILLIS -> "ms"
            UnitKind.FRAMES -> "帧"
            UnitKind.PERCENT -> "%"
            UnitKind.PERCENT_OR_PX -> "%"
        }

    fun rangeFor(unit: DimensionUnit): ClosedFloatingPointRange<Double> =
        if (kind == UnitKind.PERCENT_OR_PX && unit == DimensionUnit.PX) pxMin..pxMax else min..max

    fun stepFor(unit: DimensionUnit): Double =
        if (kind == UnitKind.PERCENT_OR_PX && unit == DimensionUnit.PX) pxStep else step

    fun sliderRangeFor(unit: DimensionUnit): ClosedFloatingPointRange<Double> =
        if (kind == UnitKind.PERCENT_OR_PX && unit == DimensionUnit.PX) sliderPxMin..sliderPxMax
        else sliderMin..sliderMax
}

object Params {
    val SPECS: List<ParamSpec> = listOf(
        ParamSpec(
            key = "base_height", label = "舒张结束的高度", group = ParamGroup.SHAPE,
            kind = UnitKind.PERCENT_OR_PX, min = 1.0, max = 4096.0, step = 1.0,
            sliderMin = 20.0, sliderMax = 300.0, sliderPxMin = 40.0, sliderPxMax = 2048.0,
        ),
        ParamSpec(
            key = "base_width", label = "舒张结束的宽度", group = ParamGroup.SHAPE,
            kind = UnitKind.PERCENT_OR_PX, min = 1.0, max = 4096.0, step = 1.0,
            sliderMin = 20.0, sliderMax = 300.0, sliderPxMin = 40.0, sliderPxMax = 2048.0,
        ),
        ParamSpec(
            key = "pressed_height", label = "压缩结束的高度", group = ParamGroup.SHAPE,
            kind = UnitKind.PERCENT_OR_PX, min = 1.0, max = 100.0, step = 0.5,
            sliderMin = 10.0, sliderMax = 100.0, sliderPxMin = 10.0, sliderPxMax = 1024.0,
        ),
        ParamSpec(
            key = "pressed_width", label = "压缩结束的宽度", group = ParamGroup.SHAPE,
            kind = UnitKind.PERCENT_OR_PX, min = 1.0, max = 800.0, step = 5.0,
            sliderMin = 50.0, sliderMax = 400.0, sliderPxMin = 10.0, sliderPxMax = 2048.0,
        ),
        ParamSpec(
            key = "press_ms", label = "下压时长", group = ParamGroup.TIMING,
            kind = UnitKind.MILLIS, min = 20.0, max = 10000.0, step = 10.0,
            sliderMin = 20.0, sliderMax = 1000.0,
        ),
        ParamSpec(
            key = "release_ms", label = "上弹时长", group = ParamGroup.TIMING,
            kind = UnitKind.MILLIS, min = 20.0, max = 10000.0, step = 10.0,
            sliderMin = 20.0, sliderMax = 1000.0,
        ),
        ParamSpec(
            key = "top_hold_ms", label = "顶部停顿", group = ParamGroup.TIMING,
            kind = UnitKind.MILLIS, min = 0.0, max = 10000.0, step = 10.0,
            sliderMin = 0.0, sliderMax = 1000.0,
        ),
        ParamSpec(
            key = "bottom_hold_ms", label = "底部停顿", group = ParamGroup.TIMING,
            kind = UnitKind.MILLIS, min = 0.0, max = 10000.0, step = 10.0,
            sliderMin = 0.0, sliderMax = 1000.0,
        ),
        ParamSpec(
            key = "ease_start_percent", label = "起步加速距离", group = ParamGroup.EASING,
            kind = UnitKind.PERCENT, min = 0.0, max = 100.0, step = 1.0,
            sliderMin = 0.0, sliderMax = 100.0,
        ),
        ParamSpec(
            key = "ease_end_percent", label = "到位减速距离", group = ParamGroup.EASING,
            kind = UnitKind.PERCENT, min = 0.0, max = 100.0, step = 1.0,
            sliderMin = 0.0, sliderMax = 100.0,
        ),
        ParamSpec(
            key = "transition_frames", label = "每段最多过渡帧", group = ParamGroup.EASING,
            kind = UnitKind.FRAMES, min = 1.0, max = 120.0, step = 1.0,
            sliderMin = 1.0, sliderMax = 30.0,
        ),
    )

    fun spec(key: String): ParamSpec = SPECS.first { it.key == key }

    val INTEGER_KEYS = setOf("transition_frames", "press_ms", "release_ms", "top_hold_ms", "bottom_hold_ms")
}

/**
 * The eleven dials plus their four units. Defaults match q_bounce_config.json of the
 * desktop original.
 */
data class BounceSettings(
    val baseWidth: Double = 100.0,
    val baseWidthUnit: DimensionUnit = DimensionUnit.PERCENT,
    val baseHeight: Double = 100.0,
    val baseHeightUnit: DimensionUnit = DimensionUnit.PERCENT,
    val pressedHeight: Double = 49.0,
    val pressedHeightUnit: DimensionUnit = DimensionUnit.PERCENT,
    val pressedWidth: Double = 200.0,
    val pressedWidthUnit: DimensionUnit = DimensionUnit.PERCENT,
    val pressMs: Int = 60,
    val releaseMs: Int = 90,
    val topHoldMs: Int = 160,
    val bottomHoldMs: Int = 170,
    val easeStartPercent: Double = 10.0,
    val easeEndPercent: Double = 14.0,
    val transitionFrames: Int = 3,
) {
    fun value(key: String): Double = when (key) {
        "base_width" -> baseWidth
        "base_height" -> baseHeight
        "pressed_height" -> pressedHeight
        "pressed_width" -> pressedWidth
        "press_ms" -> pressMs.toDouble()
        "release_ms" -> releaseMs.toDouble()
        "top_hold_ms" -> topHoldMs.toDouble()
        "bottom_hold_ms" -> bottomHoldMs.toDouble()
        "ease_start_percent" -> easeStartPercent
        "ease_end_percent" -> easeEndPercent
        "transition_frames" -> transitionFrames.toDouble()
        else -> error("unknown parameter $key")
    }

    fun withValue(key: String, raw: Double): BounceSettings {
        val spec = Params.spec(key)
        val unit = unitOf(key) ?: DimensionUnit.PERCENT
        val value = raw.coerceIn(spec.rangeFor(unit)).let {
            when {
                spec.kind == UnitKind.MILLIS -> (it / 10.0).roundToLong() * 10.0
                spec.kind == UnitKind.FRAMES -> it.roundToLong().toDouble()
                spec.kind == UnitKind.PERCENT_OR_PX && unit == DimensionUnit.PX -> it.roundToLong().toDouble()
                else -> it
            }
        }
        return when (key) {
            "base_width" -> copy(baseWidth = value)
            "base_height" -> copy(baseHeight = value)
            "pressed_height" -> copy(pressedHeight = value)
            "pressed_width" -> copy(pressedWidth = value)
            "press_ms" -> copy(pressMs = value.toInt())
            "release_ms" -> copy(releaseMs = value.toInt())
            "top_hold_ms" -> copy(topHoldMs = value.toInt())
            "bottom_hold_ms" -> copy(bottomHoldMs = value.toInt())
            "ease_start_percent" -> copy(easeStartPercent = value)
            "ease_end_percent" -> copy(easeEndPercent = value)
            "transition_frames" -> copy(transitionFrames = value.toInt())
            else -> error("unknown parameter $key")
        }
    }

    fun unitOf(key: String): DimensionUnit? = when (key) {
        "base_width" -> baseWidthUnit
        "base_height" -> baseHeightUnit
        "pressed_height" -> pressedHeightUnit
        "pressed_width" -> pressedWidthUnit
        else -> null
    }

    fun withUnit(key: String, unit: DimensionUnit): BounceSettings = when (key) {
        "base_width" -> copy(baseWidthUnit = unit)
        "base_height" -> copy(baseHeightUnit = unit)
        "pressed_height" -> copy(pressedHeightUnit = unit)
        "pressed_width" -> copy(pressedWidthUnit = unit)
        else -> this
    }

    /** Milliseconds of one full bounce. */
    val cycleMs: Int get() = pressMs + releaseMs + topHoldMs + bottomHoldMs

    /** Returns a user facing error message, or null when the dials are valid. */
    fun validate(): String? {
        for (spec in Params.SPECS) {
            val unit = unitOf(spec.key) ?: DimensionUnit.PERCENT
            val value = value(spec.key)
            val range = spec.rangeFor(unit)
            if (value !in range) {
                return "${spec.label}的范围是 ${fmt(range.start)}–${fmt(range.endInclusive)} ${unitLabel(spec, unit)}。"
            }
            if (spec.kind == UnitKind.PERCENT_OR_PX && unit == DimensionUnit.PX && value != value.roundToLong().toDouble()) {
                return "${spec.label}需要填写整数。"
            }
            if (spec.key in Params.INTEGER_KEYS && value != value.roundToLong().toDouble()) {
                return "${spec.label}需要填写整数。"
            }
            if (spec.kind == UnitKind.MILLIS && (value.toInt() % 10 != 0 || (value > 0 && value < 20))) {
                return "${spec.label}请填 10 的倍数，非零时至少为 20。"
            }
        }
        if (easeStartPercent + easeEndPercent > 100) {
            return "起步和到位的缓冲距离相加最多为 100%。"
        }
        return null
    }

    private fun unitLabel(spec: ParamSpec, unit: DimensionUnit): String =
        if (spec.kind == UnitKind.PERCENT_OR_PX) unit.label else spec.unitLabel

    /** Absolute pixel sizes derived from the percentages, exactly like animation_plan(). */
    fun resolve(sourceWidth: Int, sourceHeight: Int): ResolvedShape {
        val baseWidthPx = if (baseWidthUnit == DimensionUnit.PX) {
            pyRound(baseWidth).coerceAtLeast(1)
        } else {
            pyRound(sourceWidth * baseWidth / 100.0).coerceAtLeast(1)
        }
        val baseHeightPx = if (baseHeightUnit == DimensionUnit.PX) {
            pyRound(baseHeight).coerceAtLeast(1)
        } else {
            pyRound(sourceHeight * baseWidthPx.toDouble() / sourceWidth * (baseHeight / 100.0)).coerceAtLeast(1)
        }
        val pressedWidthPx = if (pressedWidthUnit == DimensionUnit.PX) {
            pyRound(pressedWidth).coerceAtLeast(1)
        } else {
            pyRound(baseWidthPx * pressedWidth / 100.0).coerceAtLeast(1)
        }
        val pressedHeightPx = if (pressedHeightUnit == DimensionUnit.PX) {
            pyRound(pressedHeight).coerceAtLeast(1)
        } else {
            pyRound(baseHeightPx * pressedHeight / 100.0).coerceAtLeast(1)
        }
        return ResolvedShape(baseWidthPx, baseHeightPx, pressedWidthPx, pressedHeightPx)
    }

    companion object {
        val DEFAULT = BounceSettings()
    }
}

data class ResolvedShape(
    val baseWidth: Int,
    val baseHeight: Int,
    val pressedWidth: Int,
    val pressedHeight: Int,
)

/** Formats a number without trailing zeros, e.g. 49.5 -> "49.5", 200.0 -> "200". */
fun fmt(value: Double): String {
    if (abs(value - value.roundToLong().toDouble()) < 1e-9) return value.roundToLong().toString()
    val text = String.format(java.util.Locale.US, "%.4f", value)
    return text.trimEnd('0').trimEnd('.')
}
