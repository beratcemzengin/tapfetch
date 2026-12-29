package app.medya.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.medya.App
import app.medya.data.ResolverEndpoint
import app.medya.data.ResolverSettings
import java.security.GeneralSecurityException
import kotlinx.coroutines.launch

enum class SaveStatus { NONE, SAVED, INVALID_ENDPOINT, FAILED }

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val store = (application as App).settings

    /** Kayıtlı değerler okunana kadar null. */
    var form by mutableStateOf<ResolverSettings?>(null)
        private set
    var status by mutableStateOf(SaveStatus.NONE)
        private set

    init {
        viewModelScope.launch { form = store.load() }
    }

    fun edit(settings: ResolverSettings) {
        form = settings
        status = SaveStatus.NONE
    }

    fun save() {
        val current = form ?: return
        val cleaned = ResolverSettings(current.endpoint.trim(), current.apiKey.trim())
        // Boş adres geçerlidir: API kullanımını kapatır.
        if (cleaned.endpoint.isNotEmpty() && ResolverEndpoint.normalize(cleaned.endpoint) == null) {
            status = SaveStatus.INVALID_ENDPOINT
            return
        }
        viewModelScope.launch {
            status = try {
                store.save(cleaned)
                SaveStatus.SAVED
            } catch (e: GeneralSecurityException) {
                SaveStatus.FAILED
            }
        }
    }
}
