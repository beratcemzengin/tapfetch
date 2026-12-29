package app.tapfetch.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

data class ApiResponse(val code: Int, val body: String)

interface ResolverApi {
    /** @throws IOException servise ulaşılamazsa. */
    suspend fun resolve(endpoint: String, apiKey: String, url: String): ApiResponse
}

object ResolverEndpoint {
    /** Kullanıcının girdiği adresi tam `/resolve` adresine çevirir; geçersizse null döner. */
    fun normalize(input: String): String? {
        val uri = LinkParser.httpsUriOrNull(input) ?: return null
        if (uri.rawQuery != null || uri.rawFragment != null) return null
        val base = uri.toASCIIString().trimEnd('/')
        return if (uri.path.orEmpty().trimEnd('/').endsWith("/resolve")) base else "$base/resolve"
    }
}

class HttpResolverApi : ResolverApi {
    override suspend fun resolve(endpoint: String, apiKey: String, url: String): ApiResponse =
        withContext(Dispatchers.IO) {
            val connection = URL(endpoint).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = CONNECT_TIMEOUT_MS
                connection.readTimeout = READ_TIMEOUT_MS
                // Yönlendirme izlenmez: API anahtarı başka bir sunucuya taşınmamalıdır.
                connection.instanceFollowRedirects = false
                connection.useCaches = false
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                connection.setRequestProperty("Accept", "application/json")
                if (apiKey.isNotEmpty()) {
                    connection.setRequestProperty("Authorization", "Bearer $apiKey")
                }
                connection.outputStream.use {
                    it.write(JSONObject().put("url", url).toString().toByteArray())
                }
                val code = connection.responseCode
                ApiResponse(code, if (code in 200..299) readBody(connection) else "")
            } finally {
                connection.disconnect()
            }
        }

    private fun readBody(connection: HttpURLConnection): String =
        connection.inputStream.bufferedReader().use { reader ->
            val body = StringBuilder()
            val buffer = CharArray(8 * 1024)
            while (true) {
                val count = reader.read(buffer)
                if (count < 0) break
                body.appendRange(buffer, 0, count)
                if (body.length > MAX_BODY_CHARS) throw IOException("Response too large")
            }
            body.toString()
        }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_TIMEOUT_MS = 60_000
        const val MAX_BODY_CHARS = 1_000_000
    }
}
