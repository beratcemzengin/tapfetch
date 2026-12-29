package app.tapfetch.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tapfetch.App
import app.tapfetch.R
import app.tapfetch.data.ResolveError
import app.tapfetch.data.ResolveResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface DownloadState {
    data object Idle : DownloadState
    data object Resolving : DownloadState
    data class Queued(val fileName: String) : DownloadState
    data class Failed(
        @param:StringRes val message: Int,
        val needsService: Boolean = false,
    ) : DownloadState
}

/** Ana ekran ve paylaşım ekranının ortak "çözümle ve kuyruğa ekle" akışı. */
class DownloadViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val mutableState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val state = mutableState.asStateFlow()

    /** Ana ekrandaki link kutusunun içeriği. */
    var input by mutableStateOf("")
        private set

    fun edit(text: String) {
        input = text
        if (mutableState.value != DownloadState.Resolving) mutableState.value = DownloadState.Idle
    }

    fun download(sharedText: String) {
        if (mutableState.value == DownloadState.Resolving) return
        mutableState.value = DownloadState.Resolving
        viewModelScope.launch {
            mutableState.value = when (val result = app.resolver.resolve(sharedText)) {
                is ResolveResult.Failure -> DownloadState.Failed(
                    message = result.error.message(),
                    needsService = result.error == ResolveError.API_NOT_CONFIGURED,
                )
                is ResolveResult.Success -> if (app.downloader.enqueue(result.media)) {
                    input = ""
                    DownloadState.Queued(result.media.fileName)
                } else {
                    DownloadState.Failed(R.string.error_download_manager)
                }
            }
        }
    }
}

@StringRes
private fun ResolveError.message(): Int = when (this) {
    ResolveError.NO_LINK -> R.string.error_no_link
    ResolveError.INSECURE_LINK -> R.string.error_insecure_link
    ResolveError.UNSUPPORTED_LINK -> R.string.error_unsupported_link
    ResolveError.NOT_MEDIA -> R.string.error_not_media
    ResolveError.LINK_UNREACHABLE -> R.string.error_link_unreachable
    ResolveError.LINK_DENIED -> R.string.error_link_denied
    ResolveError.API_NOT_CONFIGURED -> R.string.error_api_not_configured
    ResolveError.DRM_PROTECTED -> R.string.error_drm
    ResolveError.ACCESS_DENIED -> R.string.error_access_denied
    ResolveError.NOT_FOUND -> R.string.error_not_found
    ResolveError.RATE_LIMITED -> R.string.error_rate_limited
    ResolveError.NETWORK -> R.string.error_network
    ResolveError.SERVER -> R.string.error_server
    ResolveError.INVALID_RESPONSE -> R.string.error_invalid_response
}
