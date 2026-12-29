package app.tapfetch.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ResolverSettings(val endpoint: String = "", val apiKey: String = "")

interface SettingsSource {
    suspend fun load(): ResolverSettings
}

/** API adresini düz, API anahtarını Android Keystore ile şifreli olarak saklar. */
class SettingsStore(context: Context) : SettingsSource {
    private val preferences = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    override suspend fun load(): ResolverSettings = withContext(Dispatchers.IO) {
        ResolverSettings(
            endpoint = preferences.getString(KEY_ENDPOINT, null).orEmpty(),
            apiKey = preferences.getString(KEY_API_KEY, null)?.let(::decrypt).orEmpty(),
        )
    }

    /** @throws GeneralSecurityException cihazın Keystore'u kullanılamıyorsa. */
    suspend fun save(settings: ResolverSettings) = withContext(Dispatchers.IO) {
        val encryptedKey = settings.apiKey.takeIf { it.isNotEmpty() }?.let(::encrypt)
        preferences.edit {
            putString(KEY_ENDPOINT, settings.endpoint)
            putString(KEY_API_KEY, encryptedKey)
        }
    }

    private fun encrypt(plain: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        return Base64.encodeToString(cipher.iv + cipher.doFinal(plain.toByteArray()), Base64.NO_WRAP)
    }

    /** Keystore anahtarı kaybolduysa null döner; kullanıcı API anahtarını yeniden girer. */
    private fun decrypt(encoded: String): String? = try {
        val data = Base64.decode(encoded, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(128, data, 0, IV_BYTES))
        String(cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES))
    } catch (e: GeneralSecurityException) {
        null
    } catch (e: IllegalArgumentException) {
        null
    }

    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER)
            .apply { init(spec) }
            .generateKey()
    }

    private companion object {
        const val KEY_ENDPOINT = "endpoint"
        const val KEY_API_KEY = "api_key"
        const val KEY_ALIAS = "resolver_api_key"
        const val PROVIDER = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
    }
}
