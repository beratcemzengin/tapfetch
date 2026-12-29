package app.medya.ui

import android.app.Application
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.medya.App
import app.medya.R
import app.medya.data.ResolveError
import app.medya.data.ResolveResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed interface DownloadState {
    data object Idle : DownloadState
    data object Resolving : DownloadState
    data class Queued(val fileName: String) : DownloadState
    data class Failed(@param:StringRes val message: Int) : DownloadState
}

/** Ana ekran ve paylaşım ekranının ortak "çözümle ve kuyruğa ekle" akışı. */
class DownloadViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App
    private val mutableState = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val state = mutableState.asStateFlow()

    fun download(sharedText: String) {
        if (mutableState.value == DownloadState.Resolving) return
        mutableState.value = DownloadState.Resolving
        viewModelScope.launch {
            mutableState.value = when (val result = app.resolver.resolve(sharedText)) {
                is ResolveResult.Failure -> DownloadState.Failed(result.error.message())
                is ResolveResult.Success -> app.downloader.enqueue(result.media)
                    ?.let { DownloadState.Queued(it) }
                    ?: DownloadState.Failed(R.string.error_download_manager)
            }
        }
    }
}

@StringRes
private fun ResolveError.message(): Int = when (this) {
    ResolveError.NO_LINK -> R.string.error_no_link
    ResolveError.INSECURE_LINK -> R.string.error_insecure_link
    ResolveError.UNSUPPORTED_LINK -> R.string.error_unsupported_link
    ResolveError.API_NOT_CONFIGURED -> R.string.error_api_not_configured
    ResolveError.DRM_PROTECTED -> R.string.error_drm
    ResolveError.ACCESS_DENIED -> R.string.error_access_denied
    ResolveError.NOT_FOUND -> R.string.error_not_found
    ResolveError.RATE_LIMITED -> R.string.error_rate_limited
    ResolveError.NETWORK -> R.string.error_network
    ResolveError.SERVER -> R.string.error_server
    ResolveError.INVALID_RESPONSE -> R.string.error_invalid_response
}
