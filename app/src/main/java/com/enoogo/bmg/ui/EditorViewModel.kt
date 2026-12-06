package com.enoogo.bmg.ui

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.documentfile.provider.DocumentFile
import com.enoogo.bmg.core.AnimationPlan
import com.enoogo.bmg.core.AutoCompressor
import com.enoogo.bmg.core.BounceSettings
import com.enoogo.bmg.core.CompressionSettings
import com.enoogo.bmg.core.DimensionUnit
import com.enoogo.bmg.core.GifExporter
import com.enoogo.bmg.core.ParamCode
import com.enoogo.bmg.core.animationPlan
import com.enoogo.bmg.core.withoutTarget
import com.enoogo.bmg.data.AppPrefs
import com.enoogo.bmg.data.ImageLoader
import com.enoogo.bmg.data.Saver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** One loaded picture with its own dials, mirroring the tab bar of the desktop version. */
data class ImageTab(
    val uri: Uri,
    val displayName: String,
    val bitmap: Bitmap,
    val settings: BounceSettings,
    val stem: String,
    val includeCode: Boolean,
)

data class ShareRequest(val file: File, val mimeType: String)

class EditorViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = AppPrefs(application)

    var tabs by mutableStateOf<List<ImageTab>>(emptyList())
        private set
    var activeIndex by mutableIntStateOf(-1)
        private set
    var working by mutableStateOf(false)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    var progressLabel by mutableStateOf("")
        private set
    var status by mutableStateOf("")
        private set
    var message by mutableStateOf<String?>(null)
    var messageAction by mutableStateOf<Pair<String, () -> Unit>?>(null)
    var error by mutableStateOf<String?>(null)
    var includeCodeState by mutableStateOf(prefs.includeCode)
        private set
    var folderTree by mutableStateOf(prefs.outputTree)
        private set
    var folderLabel by mutableStateOf(prefs.outputTreeLabel ?: "下载/${Saver.DEFAULT_SUBFOLDER}")
        private set
    var shareRequest by mutableStateOf<ShareRequest?>(null)
        private set
    var lastSaved by mutableStateOf<Saver.Saved?>(null)
        private set

    /** Export compression applies to every picture and survives restarts. */
    var compression by mutableStateOf(prefs.compression.normalized())
        private set

    val active: ImageTab? get() = tabs.getOrNull(activeIndex)
    val settings: BounceSettings get() = active?.settings ?: prefs.defaults
    val canGenerate: Boolean get() = active != null && !working

    fun planFor(tab: ImageTab): AnimationPlan = animationPlan(tab.bitmap.width, tab.bitmap.height, tab.settings)

    fun currentCode(): String? = runCatching { ParamCode.encode(settings) }.getOrNull()

    fun suffix(settings: BounceSettings, include: Boolean): String =
        if (!include) "" else runCatching { "_Q_" + ParamCode.encode(settings) }.getOrElse { "" }

    fun fileName(tab: ImageTab): String {
        val suffix = suffix(tab.settings, tab.includeCode)
        return safeStem(tab.stem) + suffix + ".gif"
    }

    /** Strips a typed ".gif" and characters that would break SAF or MediaStore names. */
    private fun safeStem(stem: String): String {
        val trimmed = stem.trim().removeSuffix(".gif").removeSuffix(".GIF")
        val cleaned = trimmed.replace(Regex("[\\\\/:*?\"<>|\\u0000-\\u001F]"), "_").trim().trimEnd('.')
        return cleaned.ifBlank { "Q弹表情包" }
    }

    fun addImages(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val context = getApplication<Application>()
        val base = active?.settings ?: prefs.defaults
        val includeCode = active?.includeCode ?: prefs.includeCode
        viewModelScope.launch {
            working = true
            progressLabel = "正在载入 ${uris.size} 张图片…"
            val failures = ArrayList<String>()
            val added = ArrayList<ImageTab>()
            for (uri in uris) {
                try {
                    val bitmap = withContext(Dispatchers.IO) { ImageLoader.load(context, uri) }
                    val name = displayName(context, uri)
                    added += ImageTab(
                        uri = uri,
                        displayName = name,
                        bitmap = bitmap,
                        settings = base,
                        stem = name.substringBeforeLast('.').ifBlank { name },
                        includeCode = includeCode,
                    )
                } catch (error: Exception) {
                    failures += "${displayName(context, uri)}：${error.message ?: "无法读取"}"
                }
            }
            working = false
            progressLabel = ""
            if (added.isNotEmpty()) {
                val start = tabs.size
                tabs = tabs + added
                select(start)
            }
            if (failures.isNotEmpty()) error = failures.joinToString("\n")
            else if (added.isEmpty()) error = "没有可以载入的图片。"
        }
    }

    fun select(index: Int) {
        if (index in tabs.indices) {
            activeIndex = index
            includeCodeState = tabs[index].includeCode
            lastSaved = null
            refreshStatus()
        }
    }

    fun remove(index: Int) {
        if (index !in tabs.indices) return
        val list = tabs.toMutableList().apply { removeAt(index) }
        tabs = list
        activeIndex = when {
            list.isEmpty() -> -1
            index < list.size -> index
            else -> list.size - 1
        }
        if (activeIndex >= 0) includeCodeState = list[activeIndex].includeCode
        refreshStatus()
    }

    fun updateSettings(settings: BounceSettings) {
        val tab = active ?: return
        tabs = tabs.toMutableList().also { it[activeIndex] = tab.copy(settings = settings) }
        refreshStatus()
    }

    fun setUnit(key: String, unit: DimensionUnit) {
        val tab = active ?: return
        updateSettings(tab.settings.withUnit(key, unit))
    }

    fun setStem(stem: String) {
        val tab = active ?: return
        tabs = tabs.toMutableList().also {
            it[activeIndex] = tab.copy(stem = stem)
        }
    }

    fun setIncludeCode(include: Boolean) {
        val tab = active ?: return
        prefs.includeCode = include
        includeCodeState = include
        tabs = tabs.toMutableList().also { it[activeIndex] = tab.copy(includeCode = include) }
    }

    fun updateCompression(value: CompressionSettings) {
        val normalized = value.normalized()
        if (normalized == compression) return
        compression = normalized
        prefs.compression = normalized
        refreshStatus()
    }

    fun applyPreset(preset: CompressionSettings.Preset) {
        updateCompression(preset.settings.copy(targetKb = compression.targetKb))
    }

    fun setTargetKb(kb: Int?) = updateCompression(compression.copy(targetKb = kb))

    fun saveAsDefault() {
        prefs.defaults = settings
        message = "已保存为默认设置"
    }

    fun applyCode(text: String) {
        val decoded = runCatching { ParamCode.decode(text) }
        decoded.onSuccess {
            updateSettings(it)
            message = "已应用全部 11 项参数"
        }.onFailure {
            error = it.message ?: "参数码无效"
        }
    }

    fun setFolder(tree: Uri?) {
        val context = getApplication<Application>()
        if (tree == null) {
            prefs.outputTree = null
            prefs.outputTreeLabel = null
            folderTree = null
            folderLabel = "下载/${Saver.DEFAULT_SUBFOLDER}"
            return
        }
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                tree,
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    android.content.Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
            )
        }
        val label = DocumentFile.fromTreeUri(context, tree)?.name?.takeIf { it.isNotBlank() }
            ?: "所选文件夹"
        prefs.outputTree = tree
        prefs.outputTreeLabel = label
        folderTree = tree
        folderLabel = label
    }

    /** Generates the current picture and saves it to the configured folder. */
    fun save() = generate(share = false)

    /** Generates the current picture and hands it to the system share sheet. */
    fun share() = generate(share = true)

    private fun generate(share: Boolean) {
        if (working) return
        val tab = active ?: run {
            error = "请先选择一张图片。"
            return
        }
        val problem = tab.settings.validate()
        if (problem != null) {
            error = problem
            return
        }
        working = true
        progress = 0f
        progressLabel = "正在生成 GIF…"
        viewModelScope.launch {
            try {
                val targetKb = compression.targetKb
                val file = withContext(Dispatchers.Default) {
                    if (targetKb != null) renderToTarget(tab, targetKb.toLong() * 1024) else render(tab)
                }
                if (share) {
                    shareRequest = ShareRequest(file, Saver.MIME_GIF)
                    progressLabel = ""
                    message = pendingNote
                } else {
                    val saved = withContext(Dispatchers.IO) { store(file, fileName(tab)) }
                    lastSaved = saved
                    message = buildString {
                        append("已保存到 ${saved.location} · ")
                        append(sizeLabel(file.length()))
                        pendingNote?.let { append(" · ").append(it) }
                    }
                    pendingNote = null
                    messageAction = "分享" to { share() }
                    progressLabel = ""
                }
            } catch (error: Exception) {
                progressLabel = ""
                this@EditorViewModel.error = error.message ?: "生成失败，请重试。"
            } finally {
                working = false
                refreshStatus()
            }
        }
    }

    /** Set when a target size could not be reached, consumed by the toast. */
    private var pendingNote: String? = null

    private fun cacheTarget(tab: ImageTab): File {
        val directory = File(getApplication<Application>().cacheDir, "gifs")
        directory.mkdirs()
        directory.listFiles()?.forEach { if (!it.isDirectory) it.delete() }
        return File(directory, fileName(tab))
    }

    private fun render(tab: ImageTab): File {
        val target = cacheTarget(tab)
        target.outputStream().buffered().use { output ->
            val result = GifExporter.export(
                source = tab.bitmap,
                settings = tab.settings,
                output = output,
                compression = compression.withoutTarget(),
            ) { done, total ->
                progress = done.toFloat() / total
                progressLabel = "正在生成 GIF… $done/$total 帧"
            }
            lastResultText = describe(result, compression)
        }
        return target
    }

    /** Walks the quality ladder until the file fits [targetBytes]. */
    private fun renderToTarget(tab: ImageTab, targetBytes: Long): File {
        val target = cacheTarget(tab)
        val outcome = AutoCompressor.compress(
            source = tab.bitmap,
            settings = tab.settings,
            targetBytes = targetBytes,
            outFile = target,
            base = compression,
            onFrame = { done, total ->
                progress = done.toFloat() / total
                progressLabel = "正在压缩… $done/$total 帧"
            },
            onAttempt = { done, total, options, bytes ->
                progress = done.toFloat() / total
                progressLabel = "正在压缩 $done/$total 档 · ${options.summary()} · ${sizeLabel(bytes)}"
            },
        )
        lastResultText = describe(outcome.result, outcome.settings) +
            if (outcome.reached) "" else "（已到极限，仍大于目标）"
        pendingNote = if (outcome.reached) {
            null
        } else {
            "目标 ${targetBytes / 1024} KB 压不到，已输出最小版本 ${sizeLabel(outcome.bytes)}"
        }
        return target
    }

    private fun describe(result: GifExporter.Result, options: CompressionSettings): String = buildString {
        append("${result.canvasWidth} × ${result.canvasHeight} · ${result.frameCount} 帧 · ")
        append("${result.cycleMs / 1000.0} 秒/轮 · ${sizeLabel(result.bytes)}")
        if (!options.isOriginal) append(" · ${options.summary()}")
    }

    private fun sizeLabel(bytes: Long): String =
        if (bytes >= 1024 * 1024) "%.1f MB".format(bytes / 1024.0 / 1024.0)
        else "%.0f KB".format(bytes / 1024.0)

    private fun store(file: File, name: String): Saver.Saved {
        val context = getApplication<Application>()
        val tree = folderTree
        return if (tree != null) {
            runCatching { Saver.saveToTree(context, tree, name, file) }
                .getOrElse {
                    // The picked folder may have been removed; fall back to Downloads.
                    setFolder(null)
                    Saver.saveToDownloads(context, name, file)
                }
        } else {
            Saver.saveToDownloads(context, name, file)
        }
    }

    var lastResultText by mutableStateOf("")
        private set

    fun refreshStatus() {
        val tab = active ?: run {
            status = ""
            return
        }
        status = "${tab.displayName} · ${tab.bitmap.width} × ${tab.bitmap.height}"
    }

    fun consumeMessage() {
        message = null
        messageAction = null
    }

    fun consumeShare() {
        shareRequest = null
    }

    private fun displayName(context: Application, uri: Uri): String {
        val fromProvider = runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (index >= 0 && cursor.moveToFirst()) cursor.getString(index) else null
            }
        }.getOrNull()
        return fromProvider?.takeIf { it.isNotBlank() } ?: uri.lastPathSegment?.substringAfterLast('/')
            ?: "image"
    }
}
