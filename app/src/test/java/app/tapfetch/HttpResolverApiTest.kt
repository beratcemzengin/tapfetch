package app.tapfetch

import app.tapfetch.data.ApiResponse
import app.tapfetch.data.HttpResolverApi
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpResolverApiTest {
    /** Tek isteğe [response] ile yanıt verir; sonucu ve sunucunun aldığı ham isteği döndürür. */
    private fun exchange(response: String, apiKey: String): Pair<ApiResponse, String> =
        ServerSocket(0, 1, InetAddress.getLoopbackAddress()).use { server ->
            server.soTimeout = 10_000
            var request = ""
            val worker = thread {
                server.accept().use { socket ->
                    val input = socket.getInputStream().bufferedReader()
                    val headers = generateSequence { input.readLine()?.takeIf(String::isNotEmpty) }.toList()
                    val length = headers.first { it.startsWith("Content-Length:", ignoreCase = true) }
                        .substringAfter(':').trim().toInt()
                    val body = CharArray(length).also { input.read(it) }
                    request = headers.joinToString("\n") + "\n\n" + String(body)
                    socket.getOutputStream().write(response.toByteArray())
                }
            }
            val url = "http://127.0.0.1:${server.localPort}/resolve"
            val result = runBlocking { HttpResolverApi().resolve(url, apiKey, "https://x.com/a/status/1") }
            worker.join()
            result to request
        }

    @Test
    fun `istek sozlesmeye uygun gonderilir`() {
        val (result, request) = exchange(
            "HTTP/1.1 200 OK\r\nContent-Length: 2\r\nConnection: close\r\n\r\n{}",
            apiKey = "gizli",
        )
        assertEquals(ApiResponse(200, "{}"), result)
        assertTrue(request.startsWith("POST /resolve HTTP/1.1"))
        assertTrue(request.contains("Authorization: Bearer gizli"))
        assertTrue(request.substringAfter("\n\n").replace("\\/", "/") == """{"url":"https://x.com/a/status/1"}""")
    }

    @Test
    fun `yonlendirme izlenmez ve bos anahtar gonderilmez`() {
        val (result, request) = exchange(
            "HTTP/1.1 302 Found\r\nLocation: https://evil.example/\r\nContent-Length: 0\r\nConnection: close\r\n\r\n",
            apiKey = "",
        )
        assertEquals(ApiResponse(302, ""), result)
        assertFalse(request.contains("Authorization"))
    }
}
