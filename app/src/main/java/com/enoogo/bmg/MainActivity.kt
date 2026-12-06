package com.enoogo.bmg

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.enoogo.bmg.data.PickImagesContract
import com.enoogo.bmg.ui.BmgTheme
import com.enoogo.bmg.ui.EditorScreen
import com.enoogo.bmg.ui.EditorViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: EditorViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q &&
            checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE), 1001)
        }
        setContent {
            BmgTheme {
                // Gallery apps (Aves, Photos, ...) answer GET_CONTENT with their own
                // searchable picker, while SAF only lists documents providers.
                val pickFromOneApp = rememberLauncherForActivityResult(PickImagesContract(null)) { uris ->
                    if (uris.isNotEmpty()) viewModel.addImages(uris)
                }
                val pickFromAnyApp = rememberLauncherForActivityResult(
                    PickImagesContract("选择图片"),
                ) { uris ->
                    if (uris.isNotEmpty()) viewModel.addImages(uris)
                }
                // Fallback for folders, network drives and anything that is not a
                // picker app: the system file browser.
                val pickFiles = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenMultipleDocuments(),
                ) { uris ->
                    if (uris.isNotEmpty()) viewModel.addImages(uris)
                }
                val pickFolder = rememberLauncherForActivityResult(
                    ActivityResultContracts.OpenDocumentTree(),
                ) { uri ->
                    if (uri != null) viewModel.setFolder(uri)
                }
                EditorScreen(
                    vm = viewModel,
                    onPickApp = { intent -> launch { pickFromOneApp.launch(intent) } },
                    onPickAnyApp = { launch { pickFromAnyApp.launch(null) } },
                    onPickFiles = { launch { pickFiles.launch(arrayOf(PickImagesContract.MIME)) } },
                    onPickFolder = { launch { pickFolder.launch(null) } },
                )
            }
        }
        handleIntent(intent)
    }

    /**
     * A picker app can be uninstalled between being listed and being tapped, and
     * some ROMs ship no handler at all, so a missing activity is reported instead
     * of crashing.
     */
    private inline fun launch(block: () -> Unit) {
        runCatching(block).onFailure {
            viewModel.error = "打不开这个来源，请换一个试试。"
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Accepts pictures sent from other apps (分享到 or 用其他应用打开). */
    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        val uri = when (intent.action) {
            Intent.ACTION_SEND -> androidx.core.content.IntentCompat.getParcelableExtra(
                intent,
                Intent.EXTRA_STREAM,
                android.net.Uri::class.java,
            )

            Intent.ACTION_VIEW -> intent.data
            else -> null
        } ?: return
        viewModel.addImages(listOf(uri))
    }
}
