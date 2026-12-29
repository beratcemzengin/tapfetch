package app.medya

import android.content.ClipboardManager
import android.os.Bundle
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
import app.medya.ui.DownloadViewModel
import app.medya.ui.HomeScreen
import app.medya.ui.MedyaTheme
import app.medya.ui.SettingsScreen
import app.medya.ui.SettingsViewModel

class MainActivity : ComponentActivity() {
    private val downloads: DownloadViewModel by viewModels()
    private val settings: SettingsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MedyaTheme {
                var showSettings by rememberSaveable { mutableStateOf(false) }
                val state by downloads.state.collectAsStateWithLifecycle()
                if (showSettings) {
                    BackHandler { showSettings = false }
                    SettingsScreen(
                        form = settings.form,
                        status = settings.status,
                        onEdit = settings::edit,
                        onSave = settings::save,
                        onBack = { showSettings = false },
                    )
                } else {
                    HomeScreen(
                        state = state,
                        onPasteAndDownload = { downloads.download(clipboardText()) },
                        onOpenSettings = { showSettings = true },
                    )
                }
            }
        }
    }

    /** Pano yalnızca kullanıcı düğmeye dokunduğunda okunur. */
    private fun clipboardText(): String {
        val clip = getSystemService(ClipboardManager::class.java).primaryClip ?: return ""
        return if (clip.itemCount > 0) clip.getItemAt(0).text?.toString().orEmpty() else ""
    }
}
