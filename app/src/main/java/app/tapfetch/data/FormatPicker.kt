package app.tapfetch.data

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** yt-dlp'nin çözdüğü bir sayfadan indirilecek içerik. */
data class PageMedia(
    val title: String,
    /** yt-dlp'ye geri verilecek tek videoluk bilgi. */
    val info: JSONObject,
    val choice: FormatChoice,
)

/** [audioId] doluysa görüntü ve ses ayrı iner ve sonra birleştirilir. */
data class FormatChoice(
    val mainId: String,
    val audioId: String?,
    val extension: String,
    /** Parçalı (HLS, DASH) yayınlar süresi doğru, tek MP4 dosyasına dönüştürülmelidir. */
    val needsRemux: Boolean,
    val totalBytes: Long,
)

/** Android'in ek kod çözücü olmadan oynatıp birleştirebildiği biçimleri seçer. */
object FormatPicker {
    private const val MAX_SHORT_SIDE = 1080

    /** @throws JSONException çıktı beklenen biçimde değilse. */
    fun parse(json: String): PageMedia? {
        val root = JSONObject(json)
        // Birden çok videolu gönderilerde ilk video alınır.
        val info = root.optJSONArray("entries")?.let { firstWithFormats(it) ?: return null } ?: root
        val choice = pick(info.optJSONArray("formats") ?: return null) ?: return null
        val title = info.optString("title").ifBlank { info.optString("id", "video") }
        return PageMedia(title, info, choice)
    }

    private fun firstWithFormats(entries: JSONArray): JSONObject? =
        (0 until entries.length())
            .mapNotNull { entries.optJSONObject(it) }
            .firstOrNull { (it.optJSONArray("formats")?.length() ?: 0) > 0 }

    private fun pick(formats: JSONArray): FormatChoice? {
        val usable = (0 until formats.length())
            .mapNotNull { formats.optJSONObject(it) }
            .map(::Format)
            .filter { !it.hasDrm && (it.isDirect || it.isHls) }

        val audio = usable
            .filter { it.isDirect && it.isAudioOnly && it.ext == "m4a" && it.audioCodec.startsWith("mp4a") }
            .maxWithOrNull(compareBy<Format> { it.preference }.thenBy { it.quality }.thenBy { it.bitrate })
        val videoOnly = usable
            .filter { it.isDirect && it.isVideoOnly && it.ext == "mp4" && it.isH264 && it.fits }
            .maxWithOrNull(byQuality)
        val complete = usable
            .filter { it.isDirect && it.isComplete && it.ext == "mp4" && it.fits }
            .maxWithOrNull(byQuality)

        if (videoOnly != null && audio != null && videoOnly.shortSide > (complete?.shortSide ?: 0)) {
            // Çözünürlüğü bilinmeyen tam dosya, ayrı akışlara tercih edilmez.
            return FormatChoice(
                videoOnly.id, audio.id, "mp4", needsRemux = false,
                totalBytes = if (videoOnly.size > 0 && audio.size > 0) videoOnly.size + audio.size else -1,
            )
        }
        val single = complete
            ?: usable.filter { it.isHls && it.isComplete && it.fits }.maxWithOrNull(byQuality)
            ?: videoOnly
            ?: usable.filter { it.isDirect && it.isAudioOnly && it.ext in audioExtensions }
                .maxWithOrNull(compareBy { it.bitrate })
            ?: return null
        return FormatChoice(
            single.id, null, if (single.isHls) "mp4" else single.ext, single.isFragmented, single.size,
        )
    }

    private val byQuality = compareBy<Format> { it.shortSide }.thenBy { it.preference }.thenBy { it.bitrate }
    private val audioExtensions = setOf("m4a", "mp3", "ogg", "wav")

    private class Format(json: JSONObject) {
        val id: String = json.getString("format_id")
        val ext: String = json.optString("ext")
        private val protocol = json.optString("protocol")
        private val videoCodec = json.codec("vcodec")
        val audioCodec = json.codec("acodec")
        val shortSide = minOf(json.optInt("width"), json.optInt("height"))
        val bitrate = json.optDouble("tbr", 0.0).let { if (it.isNaN()) 0.0 else it }
        val preference = json.optInt("language_preference", -1) * 100 + json.optInt("source_preference", 0)
        /** yt-dlp, sesi sıkıştırılmış (DRC) kopyalara daha düşük değer verir. */
        val quality = json.optDouble("quality", 0.0).let { if (it.isNaN()) 0.0 else it }
        val size = json.optLong("filesize").takeIf { it > 0 } ?: json.optLong("filesize_approx", -1)
        val hasDrm = json.optBoolean("has_drm")

        val isDirect = protocol == "https" || protocol == "http"
        val isHls = protocol.startsWith("m3u8")
        val isFragmented = isHls || json.optString("container").endsWith("_dash")
        val isH264 = videoCodec.startsWith("avc1") || videoCodec.startsWith("h264")
        val isAudioOnly = videoCodec == "none" && audioCodec != "none"
        val isVideoOnly = videoCodec != "none" && audioCodec == "none"

        // Kodek bildirilmemişse dosyanın görüntü ve sesi birlikte içerdiği varsayılır.
        val isComplete = videoCodec != "none" && audioCodec != "none"
        val fits = shortSide <= MAX_SHORT_SIDE

        private fun JSONObject.codec(key: String) = if (isNull(key)) "" else optString(key)
    }
}
