package app.tapfetch

import android.content.ActivityNotFoundException
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tapfetch.ui.DownloadViewModel
import app.tapfetch.ui.HistoryViewModel
import app.tapfetch.ui.HomeScreen
import app.tapfetch.ui.TapFetchTheme
import app.tapfetch.ui.SettingsScreen
import app.tapfetch.ui.SettingsViewModel

class MainActivity : ComponentActivity() {
    private val downloads: DownloadViewModel by viewModels()
    private val settings: SettingsViewModel by viewModels()
    private val history: HistoryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TapFetchTheme {
                var showSettings by rememberSaveable { mutableStateOf(false) }
                val state by downloads.state.collectAsStateWithLifecycle()
                if (showSettings) {
                    BackHandler { showSettings = false }
                    SettingsScreen(
                        form = settings.form,
                        status = settings.status,
                        onEdit = settings::edit,
                        onSave = settings::save,
                        onTest = settings::test,
                        onBack = { showSettings = false },
                    )
                } else {
                    val items by history.items.collectAsStateWithLifecycle()
                    HomeScreen(
                        input = downloads.input,
                        state = state,
                        downloads = items,
                        showConnectHint = settings.isConnected == false,
                        onInputChange = downloads::edit,
                        onPasteAndDownload = ::pasteAndDownload,
                        onDownload = { downloads.download(downloads.input) },
                        onOpenSettings = { showSettings = true },
                        onOpen = { launch(history.openIntent(it)) },
                        onShare = { launch(history.shareIntent(it)) },
                        onRetry = history::retry,
                        onRemove = history::remove,
                    )
                }
            }
        }
    }

    /** Yapıştırılan metin kutuda da görünür ki hata olursa düzeltilebilsin. */
    private fun pasteAndDownload() {
        val text = clipboardText().trim()
        downloads.edit(text)
        downloads.download(text)
    }

    private fun launch(intent: Intent?) {
        try {
            if (intent != null) startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(this, R.string.error_no_app, Toast.LENGTH_SHORT).show()
        }
    }

    /** Pano yalnızca kullanıcı düğmeye dokunduğunda okunur. */
    private fun clipboardText(): String {
        val clip = getSystemService(ClipboardManager::class.java).primaryClip ?: return ""
        return if (clip.itemCount > 0) clip.getItemAt(0).text?.toString().orEmpty() else ""
    }
}
