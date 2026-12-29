package app.tapfetch

import app.tapfetch.data.LinkParser
import app.tapfetch.data.ParsedLink
import app.tapfetch.data.ResolveError
import org.junit.Assert.assertEquals
import org.junit.Test

class LinkParserTest {
    private fun social(text: String) = (LinkParser.parse(text) as ParsedLink.Social).url
    private fun direct(text: String) = (LinkParser.parse(text) as ParsedLink.Direct).media
    private fun error(text: String) = (LinkParser.parse(text) as ParsedLink.Invalid).error

    @Test
    fun `sosyal baglantilar taninir ve izleme parametreleri atilir`() {
        val cases = mapOf(
            "Şuna bak: https://www.instagram.com/reel/C_a-1/?igsh=abc" to "https://www.instagram.com/reel/C_a-1/",
            "https://instagram.com/user.name/p/ABC" to "https://www.instagram.com/user.name/p/ABC",
            "https://www.instagram.com/stories/user/123456/" to "https://www.instagram.com/stories/user/123456/",
            "https://youtu.be/dQw4w9WgXcQ?si=xyz" to "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://m.youtube.com/watch?t=5&v=dQw4w9WgXcQ&list=1" to "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
            "https://youtube.com/shorts/abc_-1?feature=share" to "https://www.youtube.com/shorts/abc_-1",
            "https://twitter.com/user/status/123/photo/1?s=20" to "https://x.com/user/status/123",
            "(HTTPS://X.com/i/web/status/9)." to "https://x.com/i/web/status/9",
        )
        cases.forEach { (input, expected) -> assertEquals(expected, social(input)) }
    }

    @Test
    fun `dogrudan medya baglantisi sorgusuyla korunur`() {
        val media = direct("https://cdn.example.com/a/Tatil%20Video.MP4?token=1%2F2")
        assertEquals("https://cdn.example.com/a/Tatil%20Video.MP4?token=1%2F2", media.url)
        assertEquals("Tatil Video.mp4", media.fileName)
        assertEquals("video/mp4", media.mimeType)
    }

    @Test
    fun `http ve semasiz linkler https olur`() {
        assertEquals("https://example.com/a.jpg", direct("http://example.com/a.jpg").url)
        assertEquals("https://example.com/a.jpg", direct(" example.com/a.jpg ").url)
        assertEquals("https://www.youtube.com/watch?v=abc", social("youtube.com/watch?v=abc"))
        assertEquals(ResolveError.NO_LINK, error("bu bir cümle a/b"))
    }

    @Test
    fun `turu belirsiz adres platform sayilmaz`() {
        listOf("https://example.com/file?id=1", "https://instagram.com.evil.example/reel/ABC/").forEach {
            assertEquals(it, (LinkParser.parse(it) as ParsedLink.Unknown).uri.toString())
        }
    }

    @Test
    fun `gecersiz baglantilar dogru nedenle reddedilir`() {
        assertEquals(ResolveError.NO_LINK, error("merhaba"))
        assertEquals(ResolveError.NO_LINK, error(""))
        assertEquals(ResolveError.NO_LINK, error("https://instagram.com@evil.example/a.mp4"))
        assertEquals(ResolveError.INSECURE_LINK, error("http://example.com:8080/a.jpg"))
        assertEquals(ResolveError.UNSUPPORTED_LINK, error("https://www.instagram.com/username/"))
        assertEquals(ResolveError.UNSUPPORTED_LINK, error("https://www.youtube.com/watch?list=1"))
    }
}
