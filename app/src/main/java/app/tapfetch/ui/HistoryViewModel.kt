package app.tapfetch.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tapfetch.App
import app.tapfetch.data.DownloadItem
import app.tapfetch.data.ResolvedMedia
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class HistoryViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val history = app.history

    /** İlk sorgu bitene kadar null; ekran görünmüyorken sorgulama durur. */
    val items = history.observe()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    fun remove(item: DownloadItem) {
        viewModelScope.launch { history.remove(item.id) }
    }

    fun retry(item: DownloadItem) {
        viewModelScope.launch {
            // Yeni istek kabul edilmeden eski kayıt silinmez.
            if (app.downloader.enqueue(ResolvedMedia(item.url, item.name, item.mimeType))) {
                history.remove(item.id)
            }
        }
    }

    fun openIntent(item: DownloadItem): Intent? = history.openIntent(item)
    fun shareIntent(item: DownloadItem): Intent? = history.shareIntent(item)
}
