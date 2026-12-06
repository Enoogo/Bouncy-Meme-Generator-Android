package com.enoogo.bmg.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.enoogo.bmg.core.AnimationPlan
import com.enoogo.bmg.core.BounceSettings
import com.enoogo.bmg.core.CompressionSettings
import com.enoogo.bmg.core.DimensionUnit
import com.enoogo.bmg.core.ParamGroup
import com.enoogo.bmg.core.ParamSpec
import com.enoogo.bmg.core.Params
import com.enoogo.bmg.core.UnitKind
import com.enoogo.bmg.core.fmt
import com.enoogo.bmg.data.ImagePicker
import com.enoogo.bmg.data.PickerTarget
import com.enoogo.bmg.data.Saver
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorScreen(
    vm: EditorViewModel,
    onPickApp: (Intent) -> Unit,
    onPickAnyApp: () -> Unit,
    onPickFiles: () -> Unit,
    onPickFolder: () -> Unit,
) {
    val snackbarHost = remember { SnackbarHostState() }
    val context = LocalContext.current
    var showSaveDialog by remember { mutableStateOf(false) }
    var showCodeDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    val openPicker: () -> Unit = { showPicker = true }

    LaunchedEffect(vm.message) {
        val message = vm.message ?: return@LaunchedEffect
        val action = vm.messageAction
        val result = snackbarHost.showSnackbar(
            message = message,
            actionLabel = action?.first,
            withDismissAction = true,
        )
        if (result == SnackbarResult.ActionPerformed) action?.second?.invoke()
        vm.consumeMessage()
    }

    LaunchedEffect(vm.shareRequest) {
        val request = vm.shareRequest ?: return@LaunchedEffect
        runCatching { context.startActivity(shareIntent(context, request)) }
            .onFailure { vm.error = "没有可以接收分享的应用。" }
        vm.consumeShare()
    }

    Scaffold(
        modifier = Modifier.imePadding(),
        topBar = {
            TopAppBar(
                title = { Text("Q弹表情包") },
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = "更多")
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("参数码…") },
                                onClick = {
                                    showMenu = false
                                    showCodeDialog = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("保存为默认设置") },
                                onClick = {
                                    showMenu = false
                                    vm.saveAsDefault()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("选择保存文件夹…") },
                                onClick = {
                                    showMenu = false
                                    onPickFolder()
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("使用默认文件夹（下载）") },
                                onClick = {
                                    showMenu = false
                                    vm.setFolder(null)
                                },
                            )
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHost) },
        bottomBar = {
            ActionBar(
                vm = vm,
                onPickImages = openPicker,
                onSave = { showSaveDialog = true },
                onShare = { vm.share() },
            )
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .padding(inner)
                .fillMaxSize(),
        ) {
            ImageStrip(
                tabs = vm.tabs,
                activeIndex = vm.activeIndex,
                onSelect = vm::select,
                onRemove = vm::remove,
                onAdd = openPicker,
            )
            PreviewCard(
                tab = vm.active,
                plan = vm.active?.let { remember(it.settings, it.bitmap) { vm.planFor(it) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(0.95f)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                onPick = openPicker,
            )
            MetaRow(vm)
            LazyColumn(
                modifier = Modifier.weight(1.3f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item(key = "name") { NameCard(vm) }
                item(key = "compress") { CompressCard(vm) }
                items(ParamGroup.entries.toList(), key = { it.name }) { group ->
                    ParamCard(vm, group)
                }
                item(key = "actions") {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        ),
                        shape = RoundedCornerShape(20.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            TextButton(onClick = { vm.saveAsDefault() }) { Text("保存配置") }
                            TextButton(onClick = { showCodeDialog = true }) { Text("导出参数") }
                            Spacer(Modifier.weight(1f))
                            Text(
                                text = "by Enoogo",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 8.dp, top = 14.dp),
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSaveDialog) {
        SaveDialog(
            vm = vm,
            onDismiss = { showSaveDialog = false },
            onPickFolder = {
                showSaveDialog = false
                onPickFolder()
            },
            onConfirm = {
                showSaveDialog = false
                vm.save()
            },
        )
    }

    if (showCodeDialog) {
        CodeDialog(vm = vm, onDismiss = { showCodeDialog = false })
    }

    if (showPicker) {
        PickerSheet(
            onDismiss = { showPicker = false },
            onPickApp = { intent ->
                showPicker = false
                onPickApp(intent)
            },
            onPickAnyApp = {
                showPicker = false
                onPickAnyApp()
            },
            onPickFiles = {
                showPicker = false
                onPickFiles()
            },
        )
    }

    vm.error?.let { message ->
        AlertDialog(
            onDismissRequest = { vm.error = null },
            title = { Text("提示") },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = { vm.error = null }) { Text("知道了") }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PickerSheet(
    onDismiss: () -> Unit,
    onPickApp: (Intent) -> Unit,
    onPickAnyApp: () -> Unit,
    onPickFiles: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        PickerSheetContent(
            onPickApp = onPickApp,
            onPickAnyApp = onPickAnyApp,
            onPickFiles = onPickFiles,
        )
    }
}

/**
 * Lists the picker apps installed on the device first, because that is the path
 * users expect from other apps ("open from Aves"): the chosen app opens its own
 * screen where the picture can be searched for. The system file browser stays
 * available for folders, network storage and everything else.
 */
@Composable
internal fun PickerSheetContent(
    onPickApp: (Intent) -> Unit,
    onPickAnyApp: () -> Unit,
    onPickFiles: () -> Unit,
    previewTargets: List<PickerTarget>? = null,
) {
    val context = LocalContext.current
    val installed = remember(context) { ImagePicker.installedTargets(context) }
    val apps = previewTargets ?: installed
    Column(Modifier.padding(bottom = 20.dp)) {
        Text(
            text = "从哪儿选择图片",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 6.dp),
        )
        apps.forEach { target ->
            PickerRow(
                title = target.label,
                subtitle = "在这个应用里搜索并选择",
                onClick = { onPickApp(target.intent) },
                leading = { AppIcon(target.icon) },
            )
        }
        if (apps.isEmpty()) {
            Text(
                text = "没有找到相册类应用，可以用下面的方式选择。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
        )
        PickerRow(
            title = "在其他应用中选择",
            subtitle = "由系统列出全部可用的应用",
            onClick = onPickAnyApp,
            leading = { PlaceholderIcon(Icons.Filled.Search) },
        )
        PickerRow(
            title = "浏览文件",
            subtitle = "系统文件选择器，可进入任意文件夹",
            onClick = onPickFiles,
            leading = { PlaceholderIcon(Icons.Filled.List) },
        )
        Text(
            text = if (apps.isEmpty()) {
                "装好 Aves 等相册后，它们会出现在这里，点进去就能搜索选图。"
            } else {
                "点上面的应用即可在它里面搜索选图；只想找某个文件夹或网盘时用「浏览文件」。"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp),
        )
    }
}

@Composable
private fun PickerRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    leading: @Composable () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) { leading() }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun AppIcon(drawable: Drawable?) {
    val bitmap = remember(drawable) { drawable.toIconBitmap() }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
        )
    } else {
        PlaceholderIcon(Icons.Filled.Add)
    }
}

@Composable
private fun PlaceholderIcon(vector: ImageVector) {
    Icon(
        imageVector = vector,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(22.dp),
    )
}

/** Launcher icons are adaptive on modern Android, so they are rasterised once. */
private fun Drawable?.toIconBitmap(sizePx: Int = 144): ImageBitmap? {
    val source = this ?: return null
    return runCatching {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        source.setBounds(0, 0, sizePx, sizePx)
        source.draw(android.graphics.Canvas(bitmap))
        bitmap.asImageBitmap()
    }.getOrNull()
}

@Composable
private fun ImageStrip(
    tabs: List<ImageTab>,
    activeIndex: Int,
    onSelect: (Int) -> Unit,
    onRemove: (Int) -> Unit,
    onAdd: () -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(tabs) { index, tab ->
            val selected = index == activeIndex
            FilterChip(
                selected = selected,
                onClick = { onSelect(index) },
                label = {
                    Text(
                        text = tab.displayName,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                trailingIcon = if (selected) {
                    {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "移除",
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onRemove(index) },
                        )
                    }
                } else {
                    null
                },
            )
        }
        item {
            AssistChip(
                onClick = onAdd,
                label = { Text("添加") },
                leadingIcon = { Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
            )
        }
    }
}

@Composable
private fun PreviewCard(
    tab: ImageTab?,
    plan: AnimationPlan?,
    modifier: Modifier = Modifier,
    onPick: () -> Unit,
) {
    Card(
        modifier = modifier.heightIn(min = 150.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CheckerboardBackground(Modifier.fillMaxSize())
            if (tab == null || plan == null) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "把表情包做成 Q弹 GIF",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "支持 PNG · JPEG · WebP · GIF · BMP",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "可从 Aves、相册或文件夹中选择",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                    Spacer(Modifier.height(12.dp))
                    FilledTonalButton(onClick = onPick) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("选择图片")
                    }
                }
            } else {
                BouncyCanvas(
                    image = remember(tab.bitmap) { tab.bitmap.asImageBitmap() },
                    plan = plan,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                )
            }
        }
    }
}

@Composable
private fun MetaRow(vm: EditorViewModel) {
    val tab = vm.active
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = vm.status.ifBlank { "还没有选择图片" },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        tab?.let {
            Text(
                text = "${fmt(it.settings.cycleMs / 1000.0)} 秒/轮",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ActionBar(
    vm: EditorViewModel,
    onPickImages: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
) {
    Surface(tonalElevation = 3.dp) {
        Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
            if (vm.working) {
                LinearProgressIndicator(
                    progress = { vm.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = vm.progressLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalIconButton(onClick = onPickImages, enabled = !vm.working) {
                    Icon(Icons.Filled.Add, contentDescription = "选择图片")
                }
                Button(
                    onClick = onSave,
                    enabled = vm.canGenerate,
                    modifier = Modifier.weight(1f),
                ) { Text("保存 GIF") }
                FilledTonalButton(
                    onClick = onShare,
                    enabled = vm.canGenerate,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("分享")
                }
            }
        }
    }
}


/**
 * Compression controls. Presets cover the common cases; the advanced block exposes
 * the four levers the encoder actually has (scale, palette, frame step, per-frame
 * diffing) plus the target size search.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CompressCard(vm: EditorViewModel, startExpanded: Boolean = false) {
    val settings = vm.compression
    val preset = CompressionSettings.presetOf(settings)
    var expanded by remember { mutableStateOf(startExpanded) }
    var targetText by remember { mutableStateOf(settings.targetKb?.toString() ?: "") }
    val tab = vm.active
    val fullWidth = tab?.let { remember(it.bitmap, it.settings) { vm.planFor(it).canvasWidth } }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "导出压缩",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    text = if (settings.isOriginal) "原画质" else settings.summary(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CompressionSettings.PRESETS.forEach { option ->
                    FilterChip(
                        selected = preset == option,
                        onClick = { vm.applyPreset(option) },
                        label = {
                            Text(option.label, style = MaterialTheme.typography.labelMedium)
                        },
                    )
                }
            }

            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("压到指定大小", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                Switch(
                    checked = settings.targetKb != null,
                    onCheckedChange = { on ->
                        if (on) {
                            targetText = "500"
                            vm.setTargetKb(500)
                        } else {
                            targetText = ""
                            vm.setTargetKb(null)
                        }
                    },
                )
            }
            if (settings.targetKb != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = targetText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(5)
                            targetText = digits
                            vm.setTargetKb(digits.toIntOrNull()?.takeIf { it in 20..20_000 })
                        },
                        label = { Text("目标") },
                        suffix = { Text("KB", style = MaterialTheme.typography.labelSmall) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.width(150.dp),
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "会自动逐档试压，直到不超过这个大小；常用 200 / 500 / 1024。",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            TextButton(
                onClick = { expanded = !expanded },
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp),
            ) {
                Text(if (expanded) "收起高级选项" else "高级选项", style = MaterialTheme.typography.labelLarge)
            }

            AnimatedVisibility(visible = expanded) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("宽度缩放", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        Text(
                            text = buildString {
                                append("${settings.scalePercent}%")
                                fullWidth?.let { append(" · ${(it * settings.scalePercent / 100.0).roundToInt()} px 宽") }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Slider(
                        value = settings.scalePercent.toFloat(),
                        onValueChange = { vm.updateCompression(settings.copy(scalePercent = it.roundToInt())) },
                        valueRange = CompressionSettings.MIN_SCALE.toFloat()..100f,
                        steps = 7,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(30.dp),
                    )

                    Text(
                        text = "颜色数量",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        CompressionSettings.COLOR_CHOICES.forEach { count ->
                            FilterChip(
                                selected = settings.colorCount == count,
                                onClick = { vm.updateCompression(settings.copy(colorCount = count)) },
                                label = { Text("$count", style = MaterialTheme.typography.labelMedium) },
                            )
                        }
                    }

                    Text(
                        text = "抽帧",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        (1..CompressionSettings.MAX_FRAME_STEP).forEach { step ->
                            FilterChip(
                                selected = settings.frameStep == step,
                                onClick = { vm.updateCompression(settings.copy(frameStep = step)) },
                                label = {
                                    Text(
                                        text = if (step == 1) "不抽" else "1/$step",
                                        style = MaterialTheme.typography.labelMedium,
                                    )
                                },
                            )
                        }
                    }

                    SwitchRow(
                        title = "裁掉透明边距",
                        subtitle = "每帧只存有内容的矩形，通常再省 10–20%",
                        checked = settings.optimizeFrames,
                        onChange = { vm.updateCompression(settings.copy(optimizeFrames = it)) },
                    )
                    SwitchRow(
                        title = "合并相同姿态",
                        subtitle = "相邻帧尺寸相同就合并成一帧，总时长不变",
                        checked = settings.mergeFrames,
                        onChange = { vm.updateCompression(settings.copy(mergeFrames = it)) },
                    )
                }
            }

            if (vm.lastResultText.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "上次导出：${vm.lastResultText}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun NameCard(vm: EditorViewModel) {
    val tab = vm.active ?: return
    val suffix = vm.suffix(tab.settings, tab.includeCode)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            OutlinedTextField(
                value = tab.stem,
                onValueChange = vm::setStem,
                label = { Text("文件名") },
                singleLine = true,
                suffix = { Text("$suffix.gif", style = MaterialTheme.typography.bodySmall) },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = tab.includeCode, onCheckedChange = { vm.setIncludeCode(it) })
                Spacer(Modifier.width(8.dp))
                Text("在文件名中包含参数码", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
internal fun ParamCard(vm: EditorViewModel, group: ParamGroup) {
    val settings = vm.settings
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Text(
                text = group.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(4.dp))
            Params.SPECS.filter { it.group == group }.forEachIndexed { index, spec ->
                if (index > 0) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 2.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                    )
                }
                ParamRow(
                    spec = spec,
                    settings = settings,
                    onValue = { vm.updateSettings(settings.withValue(spec.key, it)) },
                    onUnit = { vm.setUnit(spec.key, it) },
                )
            }
        }
    }
}

@Composable
private fun ParamRow(
    spec: ParamSpec,
    settings: BounceSettings,
    onValue: (Double) -> Unit,
    onUnit: (DimensionUnit) -> Unit,
) {
    val unit = settings.unitOf(spec.key) ?: DimensionUnit.PERCENT
    val value = settings.value(spec.key)
    val range = spec.sliderRangeFor(unit)
    val low = min(range.start, value)
    val high = max(range.endInclusive, value)
    var editing by remember(spec.key) { mutableStateOf(false) }

    Column(Modifier.padding(vertical = 3.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = spec.label,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            if (spec.kind == UnitKind.PERCENT_OR_PX) {
                UnitSelector(unit = unit, onUnit = onUnit)
                Spacer(Modifier.width(6.dp))
            } else {
                Text(
                    text = spec.unitLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.width(8.dp))
            }
            ValueChip(text = fmt(value), onClick = { editing = true })
        }
        if (high > low) {
            androidx.compose.material3.Slider(
                value = value.coerceIn(low, high).toFloat(),
                onValueChange = { raw ->
                    val stepped = snap(raw.toDouble(), spec.stepFor(unit))
                    onValue(stepped)
                },
                valueRange = low.toFloat()..high.toFloat(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(32.dp),
            )
        }
    }

    if (editing) {
        NumberDialog(
            title = spec.label,
            initial = fmt(value),
            hint = "范围 ${fmt(spec.rangeFor(unit).start)}–" +
                "${fmt(spec.rangeFor(unit).endInclusive)} " +
                if (spec.kind == UnitKind.PERCENT_OR_PX) unit.label else spec.unitLabel,
            onDismiss = { editing = false },
            onConfirm = { text ->
                val parsed = text.trim().replace(',', '.').toDoubleOrNull()
                if (parsed == null) {
                    false
                } else {
                    onValue(parsed)
                    editing = false
                    true
                }
            },
        )
    }
}

@Composable
private fun UnitSelector(unit: DimensionUnit, onUnit: (DimensionUnit) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        DimensionUnit.entries.forEach { option ->
            val selected = option == unit
            Surface(
                onClick = { if (!selected) onUnit(option) },
                shape = RoundedCornerShape(8.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                contentColor = if (selected) {
                    MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            ) {
                Text(
                    text = option.label,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun ValueChip(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
        )
    }
}

@Composable
private fun NumberDialog(
    title: String,
    initial: String,
    hint: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Boolean,
) {
    var text by remember { mutableStateOf(initial) }
    var invalid by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        invalid = false
                    },
                    singleLine = true,
                    isError = invalid,
                    label = { Text("数值") },
                )
                Spacer(Modifier.height(6.dp))
                Text(hint, style = MaterialTheme.typography.bodySmall)
                if (invalid) {
                    Text(
                        text = "请输入范围内的数字。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (!onConfirm(text)) invalid = true
            }) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun SaveDialog(
    vm: EditorViewModel,
    onDismiss: () -> Unit,
    onPickFolder: () -> Unit,
    onConfirm: () -> Unit,
) {
    val tab = vm.active
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("保存 GIF") },
        text = {
            Column {
                Text(
                    text = tab?.let { vm.fileName(it) } ?: "",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "保存位置",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(text = vm.folderLabel, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onPickFolder, contentPadding = PaddingValues(0.dp)) {
                    Text(if (vm.folderTree == null) "选择其他文件夹…" else "更改文件夹…")
                }
                if (vm.lastResultText.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = vm.lastResultText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@Composable
private fun CodeDialog(vm: EditorViewModel, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val code = remember(vm.settings) { vm.currentCode().orEmpty() }
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("参数码") },
        text = {
            Column {
                Text(
                    text = "把这串字母交给别人，就能复刻同样的设置。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = code.ifBlank { "—" },
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = {
                    clipboard.setText(AnnotatedString(code))
                    vm.message = "参数码已复制"
                }) { Text("复制") }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    label = { Text("粘贴参数码以应用") },
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                vm.applyCode(input)
                onDismiss()
            }, enabled = input.isNotBlank()) { Text("应用") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("关闭") } },
    )
}

@Composable
private fun CheckerboardBackground(modifier: Modifier = Modifier) {
    val light = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    Canvas(modifier) {
        val cell = 10.dp.toPx()
        drawRect(color = light, size = size)
        val dark = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.04f)
        var y = 0f
        var row = 0
        while (y < size.height) {
            var x = if (row % 2 == 0) 0f else cell
            while (x < size.width) {
                drawRect(
                    color = dark,
                    topLeft = Offset(x, y),
                    size = Size(min(cell, size.width - x), min(cell, size.height - y)),
                )
                x += cell * 2
            }
            y += cell
            row++
        }
    }
}

@Composable
private fun BouncyCanvas(image: ImageBitmap, plan: AnimationPlan, modifier: Modifier = Modifier) {
    val currentPlan by rememberUpdatedState(plan)
    var frameIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            val active = currentPlan
            if (active.frames.isEmpty()) {
                delay(200)
                continue
            }
            val index = frameIndex % active.frames.size
            delay(active.frames[index].durationMs.toLong().coerceAtLeast(16L))
            frameIndex = (frameIndex + 1) % max(1, active.frames.size)
        }
    }

    Canvas(modifier) {
        val frames = plan.frames
        if (frames.isEmpty()) return@Canvas
        val frame = frames[frameIndex % frames.size]
        val canvasWidth = plan.canvasWidth.toFloat()
        val canvasHeight = plan.canvasHeight.toFloat()
        val scale = min(size.width / canvasWidth, size.height / canvasHeight)
        if (scale <= 0f || !scale.isFinite()) return@Canvas
        val originX = (size.width - canvasWidth * scale) / 2f
        val originY = (size.height - canvasHeight * scale) / 2f
        drawBaseline(originX, originY, canvasWidth * scale, canvasHeight * scale)
        val width = (frame.width * scale).coerceAtLeast(1f)
        val height = (frame.height * scale).coerceAtLeast(1f)
        val left = originX + (canvasWidth * scale - width) / 2f
        val top = originY + canvasHeight * scale - height
        drawImage(
            image = image,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(image.width, image.height),
            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
            dstSize = IntSize(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1)),
            filterQuality = FilterQuality.Medium,
        )
    }
}

private fun DrawScope.drawBaseline(originX: Float, originY: Float, width: Float, height: Float) {
    val color = androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.12f)
    var x = originX
    val y = originY + height
    val dash = 6.dp.toPx()
    while (x < originX + width) {
        drawLine(
            color = color,
            start = Offset(x, y),
            end = Offset(min(x + dash, originX + width), y),
            strokeWidth = 1.dp.toPx() * 1.5f,
        )
        x += dash * 2
    }
}

private fun snap(value: Double, step: Double): Double {
    if (step <= 0) return value
    return (value / step).roundToInt() * step
}

private fun shareIntent(context: android.content.Context, request: ShareRequest): android.content.Intent {
    val uri = androidx.core.content.FileProvider.getUriForFile(
        context,
        "${context.packageName}.fileprovider",
        request.file,
    )
    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
        type = request.mimeType
        putExtra(android.content.Intent.EXTRA_STREAM, uri)
        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return android.content.Intent.createChooser(send, "分享 GIF").apply {
        addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
}
