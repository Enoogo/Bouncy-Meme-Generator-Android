package com.enoogo.bmg.data

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import androidx.activity.result.contract.ActivityResultContract

/**
 * A picker contract built on ACTION_GET_CONTENT instead of the Storage Access
 * Framework.
 *
 * SAF (ACTION_OPEN_DOCUMENT) only lists *documents providers*, so a gallery that
 * ships its own picker screen - Aves is the usual example - never shows up in its
 * side bar. ACTION_GET_CONTENT is what other apps use for "open from <gallery>":
 * the system offers every app that can hand a picture back, and the chosen app
 * opens its own searchable UI.
 *
 * Passing a non-null [input] launches that exact activity (one installed picker),
 * passing null wraps a generic multi-select intent in a chooser.
 */
class PickImagesContract(private val chooserTitle: String?) :
    ActivityResultContract<Intent?, List<Uri>>() {

    override fun createIntent(context: Context, input: Intent?): Intent {
        val target = input ?: genericIntent()
        return if (chooserTitle == null) target else Intent.createChooser(target, chooserTitle)
    }

    override fun parseResult(resultCode: Int, intent: Intent?): List<Uri> {
        if (resultCode != Activity.RESULT_OK || intent == null) return emptyList()
        val clip: ClipData? = intent.clipData
        if (clip != null && clip.itemCount > 0) {
            return (0 until clip.itemCount).mapNotNull { index -> clip.getItemAt(index).uri }
        }
        return listOfNotNull(intent.data)
    }

    companion object {
        const val MIME = "image/*"

        fun genericIntent(): Intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = MIME
            addCategory(Intent.CATEGORY_OPENABLE)
            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}

/** One gallery / picker app that the user can jump straight into. */
data class PickerTarget(
    val label: String,
    val icon: Drawable?,
    val intent: Intent,
)

object ImagePicker {

    /** The system file picker is offered separately, so it is filtered out here. */
    private const val DOCUMENTS_UI_PERMISSION = "android.permission.MANAGE_DOCUMENTS"

    /**
     * Apps that answer ACTION_GET_CONTENT for images, minus the system file
     * picker. Needs the `<queries>` element in the manifest on Android 11+.
     */
    fun installedTargets(context: Context, limit: Int = 6): List<PickerTarget> {
        val manager = context.packageManager
        val resolved = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                manager.queryIntentActivities(
                    PickImagesContract.genericIntent(),
                    PackageManager.ResolveInfoFlags.of(0),
                )
            } else {
                @Suppress("DEPRECATION")
                manager.queryIntentActivities(PickImagesContract.genericIntent(), 0)
            }
        } catch (error: Exception) {
            emptyList()
        }
        return targetsFrom(context, resolved, limit)
    }

    /** Pure filtering step, kept separate so it can be tested without a device. */
    internal fun targetsFrom(
        context: Context,
        resolved: List<ResolveInfo>,
        limit: Int = 6,
    ): List<PickerTarget> {
        val manager = context.packageManager
        val seen = mutableSetOf<String>()
        val targets = mutableListOf<PickerTarget>()
        for (info in resolved) {
            val activity = info.activityInfo ?: continue
            val pkg = activity.packageName ?: continue
            val name = activity.name ?: continue
            if (pkg == context.packageName) continue
            if (activity.permission == DOCUMENTS_UI_PERMISSION) continue
            if (!seen.add(pkg)) continue

            val label = runCatching { info.loadLabel(manager)?.toString() }.getOrNull()
                ?.trim().orEmpty().ifBlank { pkg }
            val intent = PickImagesContract.genericIntent().apply {
                setClassName(pkg, name)
                putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
            }
            val icon = runCatching { info.loadIcon(manager) }.getOrNull()
            targets += PickerTarget(label, icon, intent)
        }
        return targets.sortedBy { it.label.lowercase() }.take(limit)
    }
}
