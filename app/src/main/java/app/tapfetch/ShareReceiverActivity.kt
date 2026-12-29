package app.tapfetch

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import app.tapfetch.ui.DownloadState
import app.tapfetch.ui.DownloadViewModel
import app.tapfetch.ui.TapFetchTheme
import kotlinx.coroutines.launch

/**
 * Paylaş menüsünden gelen bağlantıyı onay istemeden indirir. Şeffaf pencere, sonuç Toast'ı
 * gösterilene kadar açık kalır: Android 13+, bildirim izni olmayan bir uygulamanın arka
 * plandan gösterdiği Toast'ları engeller. Geri tuşu işlemi iptal eder.
 */
class ShareReceiverActivity : ComponentActivity() {
    private val downloads: DownloadViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { TapFetchTheme { ResolvingIndicator() } }

        // Ekran döndürüldüğünde ViewModel yaşadığı için istek ikinci kez başlatılmaz.
        if (downloads.state.value == DownloadState.Idle) downloads.download(sharedText())

        lifecycleScope.launch {
            downloads.state.collect { state ->
                when (state) {
                    is DownloadState.Queued ->
                        finishWith(getString(R.string.download_queued, state.fileName))
                    DownloadState.PageStarted -> finishWith(getString(R.string.page_started))
                    is DownloadState.Failed -> finishWith(getString(state.message))
                    DownloadState.Idle, DownloadState.Resolving -> Unit
                }
            }
        }
    }

    private fun sharedText(): String =
        if (intent.action == Intent.ACTION_SEND) {
            intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString().orEmpty()
        } else {
            ""
        }

    private fun finishWith(message: String) {
        Toast.makeText(applicationContext, message, Toast.LENGTH_LONG).show()
        finish()
    }
}

@Composable
private fun ResolvingIndicator() {
    Box(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp)) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 3.dp,
            shadowElevation = 6.dp,
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(24.dp))
                Text(stringResource(R.string.resolving))
            }
        }
    }
}
