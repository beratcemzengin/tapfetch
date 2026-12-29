package app.tapfetch.data

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ProbeResult(val code: Int, val contentType: String?, val fileName: String?)

/** Bir adresin medya dosyası olup olmadığını, içeriğini indirmeden öğrenir. */
interface LinkProbe {
    /** @throws IOException sunucuya ulaşılamazsa. */
    suspend fun probe(url: String): ProbeResult
}

class HttpLinkProbe : LinkProbe {
    override suspend fun probe(url: String): ProbeResult = withContext(Dispatchers.IO) {
        val head = request(url, "HEAD")
        // Bazı sunucular HEAD isteğini reddeder ama aynı dosyayı GET ile verir.
        if (head.code in 200..299) head else request(url, "GET")
    }

    private fun request(url: String, method: String): ProbeResult {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.requestMethod = method
            connection.connectTimeout = TIMEOUT_MS
            connection.readTimeout = TIMEOUT_MS
            connection.useCaches = false
            if (method == "GET") connection.setRequestProperty("Range", "bytes=0-0")
            return ProbeResult(
                code = connection.responseCode,
                contentType = connection.contentType,
                fileName = connection.getHeaderField("Content-Disposition")
                    ?.let { dispositionName.find(it)?.groupValues?.get(1)?.trim() }
                    ?.takeIf { it.isNotEmpty() },
            )
        } finally {
            // Gövde okunmadan bağlantı kapatılır.
            connection.disconnect()
        }
    }

    private companion object {
        const val TIMEOUT_MS = 10_000
        val dispositionName = Regex("""filename="?([^";]+)"?""", RegexOption.IGNORE_CASE)
    }
}
