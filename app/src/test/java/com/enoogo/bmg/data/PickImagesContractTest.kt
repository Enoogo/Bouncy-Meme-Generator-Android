package com.enoogo.bmg.data

import android.app.Application
import android.content.ClipData
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ResolveInfo
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The picker has to reach gallery apps such as Aves, which only answer
 * ACTION_GET_CONTENT - never SAF.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class PickImagesContractTest {

    private val context: Application = ApplicationProvider.getApplicationContext()

    @Test
    fun chooserWrapsAGetContentImageIntent() {
        val intent = PickImagesContract("选择图片").createIntent(context, null)
        assertEquals(Intent.ACTION_CHOOSER, intent.action)

        @Suppress("DEPRECATION")
        val inner = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)!!
        assertEquals(Intent.ACTION_GET_CONTENT, inner.action)
        assertEquals("image/*", inner.type)
        assertEquals(true, inner.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false))
        assertTrue(inner.categories.contains(Intent.CATEGORY_OPENABLE))
        assertEquals("选择图片", intent.getCharSequenceExtra(Intent.EXTRA_TITLE))
    }

    @Test
    fun directTargetIsLaunchedWithoutAChooser() {
        val target = PickImagesContract.genericIntent().apply {
            setClassName("deckers.thibault.aves", "deckers.thibault.aves.MainActivity")
        }
        val intent = PickImagesContract(null).createIntent(context, target)
        assertEquals(Intent.ACTION_GET_CONTENT, intent.action)
        assertEquals("deckers.thibault.aves", intent.component?.packageName)
        @Suppress("DEPRECATION")
        val wrapped: Intent? = intent.getParcelableExtra(Intent.EXTRA_INTENT)
        assertNull(wrapped)
    }

    @Test
    fun multipleSelectionIsReadFromTheClipData() {
        val first = Uri.parse("content://media/external/images/media/1")
        val second = Uri.parse("content://media/external/images/media/2")
        val clip = ClipData.newRawUri("", first).apply { addItem(ClipData.Item(second)) }
        val result = Intent().apply { this.clipData = clip }

        val uris = PickImagesContract(null).parseResult(android.app.Activity.RESULT_OK, result)
        assertEquals(listOf(first, second), uris)
    }

    @Test
    fun singleSelectionIsReadFromTheDataUri() {
        val uri = Uri.parse("content://media/external/images/media/9")
        val uris = PickImagesContract(null).parseResult(
            android.app.Activity.RESULT_OK,
            Intent().setData(uri),
        )
        assertEquals(listOf(uri), uris)
    }

    @Test
    fun cancelYieldsNothing() {
        val uris = PickImagesContract(null).parseResult(
            android.app.Activity.RESULT_CANCELED,
            Intent().setData(Uri.parse("content://x/1")),
        )
        assertEquals(emptyList<Uri>(), uris)
    }

    @Test
    fun targetsSkipTheSystemFilePickerAndTheAppItself() {
        val gallery = resolveInfo("deckers.thibault.aves", "deckers.thibault.aves.MainActivity")
        val documentsUi = resolveInfo(
            "com.google.android.documentsui",
            "com.android.documentsui.picker.PickActivity",
            permission = "android.permission.MANAGE_DOCUMENTS",
        )
        val itself = resolveInfo(context.packageName, "com.enoogo.bmg.MainActivity")

        val targets = ImagePicker.targetsFrom(context, listOf(gallery, documentsUi, itself))
        assertEquals(1, targets.size)
        assertEquals("deckers.thibault.aves", targets.first().intent.component?.packageName)
    }

    @Test
    fun targetsCarryTheIntentAPickerExpects() {
        val target = ImagePicker.targetsFrom(
            context,
            listOf(resolveInfo("com.example.gallery", "com.example.gallery.Pick")),
        ).single()

        val intent = target.intent
        assertEquals(Intent.ACTION_GET_CONTENT, intent.action)
        assertEquals("image/*", intent.type)
        assertEquals(true, intent.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE, false))
        assertTrue(intent.categories.contains(Intent.CATEGORY_OPENABLE))
        assertEquals("com.example.gallery", intent.component?.className?.substringBefore(".Pick"))
    }

    @Test
    fun oneEntryPerPackageAndRespectsTheLimit() {
        val many = (1..9).map { resolveInfo("com.example.p$it", "com.example.p$it.Pick") } +
            resolveInfo("com.example.p1", "com.example.p1.Other")
        val targets = ImagePicker.targetsFrom(context, many, limit = 6)
        assertEquals(6, targets.size)
        assertEquals(6, targets.map { it.intent.component?.packageName }.toSet().size)
    }

    private fun resolveInfo(pkg: String, cls: String, permission: String? = null) = ResolveInfo().apply {
        activityInfo = ActivityInfo().apply {
            packageName = pkg
            name = cls
            this.permission = permission
            applicationInfo = context.applicationInfo
        }
        labelRes = 0
        nonLocalizedLabel = pkg.substringAfterLast('.')
    }
}
