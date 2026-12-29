package app.tapfetch.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tapfetch.App
import app.tapfetch.data.ResolverEndpoint
import app.tapfetch.data.ResolverSettings
import java.io.IOException
import java.security.GeneralSecurityException
import kotlinx.coroutines.launch

enum class SettingsStatus {
    NONE,
    SAVED,
    INVALID_ENDPOINT,
    SAVE_FAILED,
    TESTING,
    TEST_OK,
    TEST_DENIED,
    TEST_NOT_FOUND,
    TEST_SERVER_ERROR,
    TEST_UNREACHABLE,
}

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as App

    /** Kayıtlı değerler okunana kadar null. */
    var form by mutableStateOf<ResolverSettings?>(null)
        private set
    var status by mutableStateOf(SettingsStatus.NONE)
        private set

    /** Kayıtlı bir servis var mı; okunana kadar null. */
    var isConnected by mutableStateOf<Boolean?>(null)
        private set

    init {
        viewModelScope.launch {
            val saved = app.settings.load()
            form = saved
            isConnected = saved.endpoint.isNotEmpty()
        }
    }

    fun edit(settings: ResolverSettings) {
        form = settings
        status = SettingsStatus.NONE
    }

    fun save() {
        val cleaned = cleanedForm() ?: return
        // Boş adres geçerlidir: API kullanımını kapatır.
        if (cleaned.endpoint.isNotEmpty() && ResolverEndpoint.normalize(cleaned.endpoint) == null) {
            status = SettingsStatus.INVALID_ENDPOINT
            return
        }
        viewModelScope.launch {
            status = try {
                app.settings.save(cleaned)
                isConnected = cleaned.endpoint.isNotEmpty()
                SettingsStatus.SAVED
            } catch (e: GeneralSecurityException) {
                SettingsStatus.SAVE_FAILED
            }
        }
    }

    /** Medya olmayan zararsız bir adres gönderip servisin yanıt verip vermediğine bakar. */
    fun test() {
        val cleaned = cleanedForm() ?: return
        val endpoint = ResolverEndpoint.normalize(cleaned.endpoint)
        if (endpoint == null) {
            status = SettingsStatus.INVALID_ENDPOINT
            return
        }
        status = SettingsStatus.TESTING
        viewModelScope.launch {
            val result = try {
                when (app.api.resolve(endpoint, cleaned.apiKey, "https://example.com/").code) {
                    401, 403 -> SettingsStatus.TEST_DENIED
                    404, 405 -> SettingsStatus.TEST_NOT_FOUND
                    // Servis örnek adresi 4xx ile reddedebilir; bu, çalıştığını gösterir.
                    in 200..299, in 400..499 -> SettingsStatus.TEST_OK
                    else -> SettingsStatus.TEST_SERVER_ERROR
                }
            } catch (e: IOException) {
                SettingsStatus.TEST_UNREACHABLE
            }
            // Deneme sürerken form değiştiyse sonuç artık geçerli değildir.
            if (status == SettingsStatus.TESTING) status = result
        }
    }

    private fun cleanedForm(): ResolverSettings? =
        form?.let { ResolverSettings(it.endpoint.trim(), it.apiKey.trim()) }
}
