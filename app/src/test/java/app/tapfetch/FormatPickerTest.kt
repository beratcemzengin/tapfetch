package app.tapfetch

import app.tapfetch.data.FormatChoice
import app.tapfetch.data.FormatPicker
import app.tapfetch.data.PageErrors
import app.tapfetch.data.ResolveError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatPickerTest {
    private fun format(
        id: String,
        video: String = "none",
        audio: String = "none",
        height: Int = 0,
        ext: String = "mp4",
        protocol: String = "https",
        extra: String = "",
    ) = """{"format_id":"$id","vcodec":"$video","acodec":"$audio","width":${height * 16 / 9},""" +
        """"height":$height,"ext":"$ext","protocol":"$protocol","filesize":100$extra}"""

    private fun pick(vararg formats: String) =
        FormatPicker.parse("""{"title":"Deneme","formats":[${formats.joinToString()}]}""")?.choice

    private val audio = format("140", audio = "mp4a.40.2", ext = "m4a")

    @Test
    fun `en iyi H264 goruntu ses ile birlestirilir`() {
        val choice = pick(
            format("18", "avc1.42001E", "mp4a.40.2", 360),
            format("136", "avc1.4d401f", height = 720),
            format("137", "avc1.640028", height = 1080),
            format("264", "avc1.640032", height = 1440),
            format("248", "vp9", height = 1080, ext = "webm"),
            format("251", audio = "opus", ext = "webm"),
            audio,
        )
        assertEquals(FormatChoice("137", "140", "mp4", needsRemux = false, totalBytes = 200), choice)
    }

    @Test
    fun `sesin DRC kopyasi yerine aslini secer`() {
        val choice = pick(
            format("137", "avc1", height = 1080),
            format("140-drc", audio = "mp4a.40.2", ext = "m4a", extra = ""","quality":2.5,"tbr":130"""),
            format("140", audio = "mp4a.40.2", ext = "m4a", extra = ""","quality":3,"tbr":129"""),
        )
        assertEquals("140", choice?.audioId)
    }

    @Test
    fun `yeterince iyi tam dosya birlestirmeye tercih edilir`() {
        val choice = pick(
            format("tam", "avc1", "mp4a.40.2", 720),
            format("ayri", "avc1", height = 720),
            audio,
        )
        assertEquals("tam", choice?.mainId)
        assertNull(choice?.audioId)
    }

    @Test
    fun `sessiz DASH videosu da donusturulur`() {
        val choice = pick(format("d", "avc1", height = 640, extra = ""","container":"mp4_dash""""))
        assertEquals(FormatChoice("d", null, "mp4", needsRemux = true, totalBytes = 100), choice)
    }

    @Test
    fun `yalnizca HLS varsa donusturulur`() {
        val choice = pick(format("hls", "avc1", "mp4a", 720, protocol = "m3u8_native"))
        assertEquals("hls", choice?.mainId)
        assertEquals(true, choice?.needsRemux)
    }

    @Test
    fun `ses sayfalari ve bos sayfalar`() {
        assertEquals("mp3", pick(format("s", audio = "mp3", ext = "mp3"))?.extension)
        assertNull(pick())
        assertNull(pick(format("drm", "avc1", "mp4a", 720, extra = ""","has_drm":true""")))
        assertNull(FormatPicker.parse("""{"title":"Fotoğraf"}"""))
    }

    @Test
    fun `coklu gonderide ilk video alinir`() {
        val media = FormatPicker.parse(
            """{"entries":[null,{"title":"Resim"},{"title":"İlk","formats":[${format("1", "avc1", "mp4a", 720)}]}]}""",
        )
        assertEquals("İlk", media?.title)
    }

    @Test
    fun `yt-dlp hatalari siniflandirilir`() {
        mapOf(
            "ERROR: [youtube] x: Sign in to confirm you’re not a bot. Use --cookies" to ResolveError.BOT_CHECK,
            "ERROR: [Instagram] x: login required" to ResolveError.LOGIN_REQUIRED,
            "ERROR: [DRM] This video is DRM protected" to ResolveError.DRM_PROTECTED,
            "ERROR: Unsupported URL: https://example.com" to ResolveError.NO_VIDEO,
            "ERROR: [youtube] x: Video unavailable" to ResolveError.NOT_FOUND,
            "WARNING: login\nERROR: tuhaf bir sorun" to ResolveError.PAGE_FAILED,
        ).forEach { (message, expected) -> assertEquals(message, expected, PageErrors.classify(message)) }
    }
}
