package com.enoogo.bmg.data

import android.content.Context
import android.net.Uri
import com.enoogo.bmg.core.BounceSettings
import com.enoogo.bmg.core.CompressionSettings
import com.enoogo.bmg.core.DimensionUnit
import org.json.JSONObject

/** Persisted defaults, output folder and the last used settings of the app. */
class AppPrefs(context: Context) {

    private val prefs = context.getSharedPreferences("bmg_prefs", Context.MODE_PRIVATE)

    var defaults: BounceSettings
        get() = prefs.getString(KEY_DEFAULTS, null)?.let { decode(it) } ?: BounceSettings.DEFAULT
        set(value) = prefs.edit().putString(KEY_DEFAULTS, encode(value)).apply()

    var outputTree: Uri?
        get() = prefs.getString(KEY_TREE, null)?.let(Uri::parse)
        set(value) = prefs.edit().putString(KEY_TREE, value?.toString()).apply()

    var outputTreeLabel: String?
        get() = prefs.getString(KEY_TREE_LABEL, null)
        set(value) = prefs.edit().putString(KEY_TREE_LABEL, value).apply()

    var includeCode: Boolean
        get() = prefs.getBoolean(KEY_INCLUDE_CODE, true)
        set(value) = prefs.edit().putBoolean(KEY_INCLUDE_CODE, value).apply()

    /** Export compression is global: it belongs to the file, not to one picture. */
    var compression: CompressionSettings
        get() = prefs.getString(KEY_COMPRESSION, null)?.let { decodeCompression(it) }
            ?: CompressionSettings.ORIGINAL
        set(value) = prefs.edit().putString(KEY_COMPRESSION, encodeCompression(value)).apply()

    private fun encode(settings: BounceSettings): String = JSONObject().apply {
        put("base_width", settings.baseWidth)
        put("base_width_unit", settings.baseWidthUnit.label)
        put("base_height", settings.baseHeight)
        put("base_height_unit", settings.baseHeightUnit.label)
        put("pressed_height", settings.pressedHeight)
        put("pressed_height_unit", settings.pressedHeightUnit.label)
        put("pressed_width", settings.pressedWidth)
        put("pressed_width_unit", settings.pressedWidthUnit.label)
        put("press_ms", settings.pressMs)
        put("release_ms", settings.releaseMs)
        put("top_hold_ms", settings.topHoldMs)
        put("bottom_hold_ms", settings.bottomHoldMs)
        put("ease_start_percent", settings.easeStartPercent)
        put("ease_end_percent", settings.easeEndPercent)
        put("transition_frames", settings.transitionFrames)
    }.toString()

    private fun decode(text: String): BounceSettings? = try {
        val json = JSONObject(text)
        fun unit(key: String): DimensionUnit =
            if (json.optString("${key}_unit", "%") == "px") DimensionUnit.PX else DimensionUnit.PERCENT

        BounceSettings(
            baseWidth = json.optDouble("base_width", 100.0),
            baseWidthUnit = unit("base_width"),
            baseHeight = json.optDouble("base_height", 100.0),
            baseHeightUnit = unit("base_height"),
            pressedHeight = json.optDouble("pressed_height", 49.0),
            pressedHeightUnit = unit("pressed_height"),
            pressedWidth = json.optDouble("pressed_width", 200.0),
            pressedWidthUnit = unit("pressed_width"),
            pressMs = json.optInt("press_ms", 60),
            releaseMs = json.optInt("release_ms", 90),
            topHoldMs = json.optInt("top_hold_ms", 160),
            bottomHoldMs = json.optInt("bottom_hold_ms", 170),
            easeStartPercent = json.optDouble("ease_start_percent", 10.0),
            easeEndPercent = json.optDouble("ease_end_percent", 14.0),
            transitionFrames = json.optInt("transition_frames", 3),
        ).takeIf { it.validate() == null }
    } catch (error: Exception) {
        null
    }

    private fun encodeCompression(value: CompressionSettings): String = JSONObject().apply {
        put("scale", value.scalePercent)
        put("colors", value.colorCount)
        put("step", value.frameStep)
        put("optimize", value.optimizeFrames)
        put("merge", value.mergeFrames)
        put("target_kb", value.targetKb ?: 0)
    }.toString()

    private fun decodeCompression(text: String): CompressionSettings? = try {
        val json = JSONObject(text)
        CompressionSettings(
            scalePercent = json.optInt("scale", 100),
            colorCount = json.optInt("colors", 256),
            frameStep = json.optInt("step", 1),
            optimizeFrames = json.optBoolean("optimize", false),
            mergeFrames = json.optBoolean("merge", false),
            targetKb = json.optInt("target_kb", 0).takeIf { it > 0 },
        ).normalized()
    } catch (error: Exception) {
        null
    }

    private companion object {
        const val KEY_DEFAULTS = "defaults"
        const val KEY_TREE = "output_tree"
        const val KEY_TREE_LABEL = "output_tree_label"
        const val KEY_INCLUDE_CODE = "include_code"
        const val KEY_COMPRESSION = "compression"
    }
}
