package com.enoogo.bmg.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.documentfile.provider.DocumentFile
import java.io.File
import java.io.IOException

/**
 * Writes generated GIFs either into a folder the user picked through the system
 * folder picker (SAF) or, when no folder is configured, into
 * Download/Q弹表情包 through MediaStore.
 */
object Saver {

    const val MIME_GIF = "image/gif"
    const val DEFAULT_SUBFOLDER = "Q弹表情包"

    data class Saved(val uri: Uri, val fileName: String, val location: String)

    /** "name.gif" -> "name (2).gif" style uniqueness, like the batch export of the original. */
    fun uniqueName(preferred: String, exists: (String) -> Boolean): String {
        val stem = preferred.substringBeforeLast('.', preferred)
        val extension = preferred.substringAfterLast('.', "")
        val suffix = if (extension.isEmpty()) "" else ".$extension"
        var candidate = preferred
        var index = 1
        while (exists(candidate)) {
            index++
            candidate = "$stem ($index)$suffix"
        }
        return candidate
    }

    fun saveToTree(context: Context, tree: Uri, preferredName: String, source: File): Saved {
        val directory = DocumentFile.fromTreeUri(context, tree)
            ?: throw IOException("无法访问所选文件夹，请重新选择。")
        if (!directory.canWrite()) throw IOException("所选文件夹不可写入，请换一个文件夹。")
        val name = uniqueName(preferredName) { directory.findFile(it) != null }
        val document = directory.createFile(MIME_GIF, name)
            ?: throw IOException("无法在该文件夹中创建文件。")
        context.contentResolver.openOutputStream(document.uri, "w")?.use { output ->
            source.inputStream().use { it.copyTo(output, DEFAULT_BUFFER_SIZE) }
        } ?: throw IOException("无法写入该文件夹。")
        val label = directory.name?.takeIf { it.isNotBlank() } ?: "所选文件夹"
        return Saved(document.uri, document.name ?: name, "$label/${document.name ?: name}")
    }

    fun saveToDownloads(context: Context, preferredName: String, source: File): Saved {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveToMediaStore(context, preferredName, source)
        } else {
            saveToPublicFolder(preferredName, source)
        }
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun saveToMediaStore(context: Context, preferredName: String, source: File): Saved {
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val relative = "${Environment.DIRECTORY_DOWNLOADS}/$DEFAULT_SUBFOLDER"
        val name = uniqueName(preferredName) { candidate ->
            val query = resolver.query(
                collection,
                arrayOf(MediaStore.MediaColumns._ID),
                "${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=?",
                arrayOf(candidate, "$relative/"),
                null,
            )
            (query?.use { it.count > 0 }) ?: false
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, MIME_GIF)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relative)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: throw IOException("无法在下载目录中创建文件。")
        try {
            resolver.openOutputStream(uri)?.use { output ->
                source.inputStream().use { it.copyTo(output, DEFAULT_BUFFER_SIZE) }
            } ?: throw IOException("无法写入下载目录。")
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (error: Exception) {
            resolver.delete(uri, null, null)
            throw error
        }
        return Saved(uri, name, "下载/$DEFAULT_SUBFOLDER/$name")
    }

    @Suppress("DEPRECATION")
    private fun saveToPublicFolder(preferredName: String, source: File): Saved {
        val directory = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            DEFAULT_SUBFOLDER,
        )
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("无法创建下载目录。")
        }
        val name = uniqueName(preferredName) { File(directory, it).exists() }
        val target = File(directory, name)
        source.copyTo(target, overwrite = true)
        return Saved(Uri.fromFile(target), name, "下载/$DEFAULT_SUBFOLDER/$name")
    }

    fun scanFile(context: Context, file: File) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf(MIME_GIF), null)
        }
    }
}
