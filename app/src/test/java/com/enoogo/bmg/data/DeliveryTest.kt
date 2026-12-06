package com.enoogo.bmg.data

import android.content.Context
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Checks the two delivery paths: sharing through FileProvider and saving to Downloads. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class DeliveryTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun sampleGif(): File {
        val directory = File(context.cacheDir, "gifs").apply { mkdirs() }
        val file = File(directory, "示例_Q_268p.gif")
        file.writeBytes(ByteArray(2048) { (it % 251).toByte() })
        return file
    }

    @Test
    fun fileProviderExposesSharedGifs() {
        val file = sampleGif()
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        assertNotNull(uri)
        assertTrue(uri.toString().startsWith("content://${context.packageName}.fileprovider/"))
        // The provider must be able to open the very same bytes it advertised.
        val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        assertEquals(2048, bytes.size)
    }

    @Test
    fun savesIntoTheDownloadFolder() {
        val file = sampleGif()
        val saved = Saver.saveToDownloads(context, "示例_Q_268p.gif", file)
        assertEquals("示例_Q_268p.gif", saved.fileName)
        assertTrue(saved.location.contains("下载"))
        assertNotNull(saved.uri)
    }

    @Test
    fun duplicateNamesGetANumber() {
        assertEquals("a.gif", Saver.uniqueName("a.gif") { false })
        assertEquals("a (2).gif", Saver.uniqueName("a.gif") { it == "a.gif" })
        assertEquals("a (3).gif", Saver.uniqueName("a.gif") { it == "a.gif" || it == "a (2).gif" })
        assertEquals("无后缀", Saver.uniqueName("无后缀") { false })
    }
}
