package app.tapfetch

import app.tapfetch.data.ApiResponse
import app.tapfetch.data.DefaultMediaResolverRepository
import app.tapfetch.data.LinkProbe
import app.tapfetch.data.MediaTypes
import app.tapfetch.data.ProbeResult
import app.tapfetch.data.ResolveError
import app.tapfetch.data.ResolveResult
import app.tapfetch.data.ResolvedMedia
import app.tapfetch.data.ResolverApi
import app.tapfetch.data.ResolverEndpoint
import app.tapfetch.data.ResolverSettings
import app.tapfetch.data.SettingsSource
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepositoryTest {
    private val calls = mutableListOf<Triple<String, String, String>>()
    private val post = "https://x.com/user/status/1"

    private fun resolve(
        text: String = post,
        settings: ResolverSettings = ResolverSettings("https://api.example.com/", "anahtar"),
        probe: () -> ProbeResult = { error("Sunucuya sorulmamalıydı") },
        respond: () -> ApiResponse = { error("API çağrılmamalıydı") },
    ): ResolveResult = runBlocking {
        DefaultMediaResolverRepository(
            object : SettingsSource {
                override suspend fun load() = settings
            },
            object : ResolverApi {
                override suspend fun resolve(endpoint: String, apiKey: String, url: String): ApiResponse {
                    calls += Triple(endpoint, apiKey, url)
                    return respond()
                }
            },
            object : LinkProbe {
                override suspend fun probe(url: String) = probe()
            },
        ).resolve(text)
    }

    private fun failure(error: ResolveError) = ResolveResult.Failure(error)
    private fun json(body: String) = { ApiResponse(200, body) }

    @Test
    fun `dogrudan medya API'ye sorulmaz`() {
        val result = resolve("https://example.com/a.png")
        assertEquals(ResolveResult.Success(ResolvedMedia("https://example.com/a.png", "a.png", "image/png")), result)
        assertEquals(0, calls.size)
    }

    @Test
    fun `uzantisiz link icerik turune gore degerlendirilir`() {
        val url = "https://example.com/file?id=1"
        assertEquals(
            ResolveResult.Success(ResolvedMedia(url, "tatil.mp4", "video/mp4")),
            resolve(url, probe = { ProbeResult(200, "video/mp4", "tatil.mp4") }),
        )
        assertEquals(
            ResolveResult.Success(ResolvedMedia(url, "file.jpg", "image/jpeg")),
            resolve(url, probe = { ProbeResult(206, "image/jpeg", null) }),
        )
        assertEquals(
            failure(ResolveError.NOT_MEDIA),
            resolve(url, probe = { ProbeResult(200, "application/pdf", null) }),
        )
        listOf(ProbeResult(200, "text/html; charset=utf-8", null), ProbeResult(403, null, null)).forEach {
            assertEquals(ResolveResult.Page(url), resolve(url, probe = { it }))
        }
        assertEquals(failure(ResolveError.NOT_FOUND), resolve(url, probe = { ProbeResult(404, null, null) }))
        assertEquals(failure(ResolveError.LINK_UNREACHABLE), resolve(url, probe = { throw IOException() }))
    }

    @Test
    fun `sosyal baglanti API yanitiyla cozulur`() {
        val result = resolve(
            respond = json(
                """{"directMediaUrl":"https://cdn.example.com/v?id=1","fileName":"klip.mp4","mimeType":"video/mp4","isDrmProtected":false}""",
            ),
        )
        assertEquals(
            ResolveResult.Success(ResolvedMedia("https://cdn.example.com/v?id=1", "klip.mp4", "video/mp4")),
            result,
        )
        assertEquals(listOf(Triple("https://api.example.com/resolve", "anahtar", post)), calls)
    }

    @Test
    fun `DRM korumali icerik baglanti olsa da olmasa da reddedilir`() {
        val expected = failure(ResolveError.DRM_PROTECTED)
        assertEquals(expected, resolve(respond = json("""{"isDrmProtected":true}""")))
        assertEquals(
            expected,
            resolve(respond = json("""{"directMediaUrl":"https://a.example/v.mp4","isDrmProtected":true}""")),
        )
    }

    @Test
    fun `gecersiz govdeler reddedilir`() {
        listOf(
            "",
            "<html>",
            """{"directMediaUrl":"https://a.example/v.mp4"}""",
            """{"directMediaUrl":null,"isDrmProtected":false}""",
            """{"directMediaUrl":"http://a.example/v.mp4","isDrmProtected":false}""",
            """{"directMediaUrl":"https://a.example/v","isDrmProtected":false}""",
            """{"directMediaUrl":"https://a.example/v.mp4","mimeType":"text/html","isDrmProtected":false}""",
        ).forEach { assertEquals(it, failure(ResolveError.INVALID_RESPONSE), resolve(respond = json(it))) }
    }

    @Test
    fun `HTTP ve ag hatalari ayirt edilir`() {
        mapOf(
            401 to ResolveError.ACCESS_DENIED,
            403 to ResolveError.ACCESS_DENIED,
            404 to ResolveError.NOT_FOUND,
            429 to ResolveError.RATE_LIMITED,
            302 to ResolveError.SERVER,
            500 to ResolveError.SERVER,
        ).forEach { (code, error) ->
            assertEquals(failure(error), resolve(respond = { ApiResponse(code, "") }))
        }
        assertEquals(failure(ResolveError.NETWORK), resolve(respond = { throw IOException() }))
    }

    @Test
    fun `API tanimli degilse sosyal baglanti sayfa sayilir`() {
        assertEquals(ResolveResult.Page(post), resolve(settings = ResolverSettings()))
        assertEquals(0, calls.size)
    }

    @Test
    fun `endpoint tamamlanir ve https zorunludur`() {
        assertEquals("https://a.example/v1/resolve", ResolverEndpoint.normalize(" https://a.example/v1/ "))
        assertEquals("https://a.example/resolve", ResolverEndpoint.normalize("https://a.example/resolve/"))
        assertNull(ResolverEndpoint.normalize("http://a.example"))
        assertNull(ResolverEndpoint.normalize("a.example"))
        assertNull(ResolverEndpoint.normalize("https://a.example?x=1"))
    }

    @Test
    fun `dosya adi guvenli hale getirilir`() {
        assertEquals("passwd.mp4", MediaTypes.safeFileName("../../etc/passwd", "video/mp4"))
        assertEquals("uygulama_apk.mp4", MediaTypes.safeFileName("uygulama.apk", "video/mp4"))
        assertEquals("foto.png", MediaTypes.safeFileName("foto.jpg", "image/png"))
        assertEquals("medya.jpg", MediaTypes.safeFileName("???", "image/jpeg"))
        assertEquals(64, MediaTypes.safeFileName("a".repeat(500), "video/mp4").length)
    }
}
