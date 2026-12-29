package app.tapfetch.data

import java.net.URI
import java.net.URISyntaxException

enum class Platform(val label: String) { INSTAGRAM("Instagram"), YOUTUBE("YouTube"), X("X") }

sealed interface ParsedLink {
    data class Direct(val media: ResolvedMedia) : ParsedLink

    /** [url], izleme parametrelerinden arındırılmış standart gönderi adresidir. */
    data class Social(val platform: Platform, val url: String) : ParsedLink

    /** Uzantısından türü anlaşılmayan adres; içeriği sunucuya sorulmalıdır. */
    data class Unknown(val uri: URI) : ParsedLink
    data class Invalid(val error: ResolveError) : ParsedLink
}

object LinkParser {
    private val urlInText = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val bareLink = Regex("""(?:[a-z0-9-]+\.)+[a-z]{2,}/\S+""", RegexOption.IGNORE_CASE)
    private const val TRAILING_PUNCTUATION = ".,;:!?)]}'’”»…"

    private const val ID = "[A-Za-z0-9_-]+"
    private const val USER = "[A-Za-z0-9._]+"
    private val instagramPath = Regex(
        "/(?:(?:$USER/)?(?:p|reel|reels|tv)/$ID|stories/$USER/\\d+|share/(?:(?:p|reel)/)?$ID)/?",
    )
    private val youtubePath = Regex("/(?:shorts|live)/$ID/?")
    private val youtubeShortPath = Regex("/$ID/?")
    private val videoId = Regex(ID)
    private val xPath = Regex("(/(?:i/web|i|[A-Za-z0-9_]{1,15})/status/\\d+)(?:/.*)?")

    fun parse(text: String): ParsedLink {
        val raw = findUrl(text)?.trimEnd { it in TRAILING_PUNCTUATION }
            ?: return ParsedLink.Invalid(ResolveError.NO_LINK)
        val parsed = parseUri(raw) ?: return ParsedLink.Invalid(ResolveError.NO_LINK)
        val uri = toHttps(parsed) ?: return ParsedLink.Invalid(ResolveError.INSECURE_LINK)

        val host = uri.host.lowercase()
        platformOf(host)?.let { platform ->
            return socialUrl(host, uri)?.let { ParsedLink.Social(platform, it) }
                ?: ParsedLink.Invalid(ResolveError.UNSUPPORTED_LINK)
        }

        val name = lastSegment(uri)
        val mime = MediaTypes.mimeFromName(name) ?: return ParsedLink.Unknown(uri)
        return ParsedLink.Direct(
            ResolvedMedia(uri.toASCIIString(), MediaTypes.safeFileName(name, mime), mime),
        )
    }

    private fun findUrl(text: String): String? =
        urlInText.find(text)?.value
            ?: text.trim().takeIf(bareLink::matches)?.let { "https://$it" }

    /** http adresini https'e yükseltir; özel port belirtilmişse yükseltme güvenli değildir. */
    private fun toHttps(uri: URI): URI? = when {
        uri.scheme.equals("https", ignoreCase = true) -> uri
        uri.port == -1 -> URI("https" + uri.toString().substring("http".length))
        else -> null
    }

    fun httpsUriOrNull(raw: String): URI? =
        parseUri(raw.trim())?.takeIf { it.scheme.equals("https", ignoreCase = true) }

    fun lastSegment(uri: URI): String = uri.path.orEmpty().substringAfterLast('/')

    private fun parseUri(raw: String): URI? = try {
        // user:pass@host biçimi hem kimlik bilgisi sızdırır hem de gerçek sunucuyu gizler.
        URI(raw).takeIf { !it.host.isNullOrEmpty() && it.rawUserInfo == null }
    } catch (e: URISyntaxException) {
        null
    }

    private fun platformOf(host: String): Platform? = when (host) {
        "instagram.com", "www.instagram.com", "m.instagram.com" -> Platform.INSTAGRAM
        "youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com", "youtu.be",
        -> Platform.YOUTUBE
        "x.com", "www.x.com", "mobile.x.com",
        "twitter.com", "www.twitter.com", "mobile.twitter.com",
        -> Platform.X
        else -> null
    }

    private fun socialUrl(host: String, uri: URI): String? {
        val path = uri.path.orEmpty()
        return when {
            host.endsWith("instagram.com") ->
                path.takeIf(instagramPath::matches)?.let { "https://www.instagram.com$it" }

            host == "youtu.be" ->
                path.takeIf(youtubeShortPath::matches)
                    ?.let { "https://www.youtube.com/watch?v=${it.trim('/')}" }

            host.endsWith("youtube.com") -> when {
                path == "/watch" -> queryParam(uri, "v")
                    ?.takeIf(videoId::matches)
                    ?.let { "https://www.youtube.com/watch?v=$it" }
                youtubePath.matches(path) -> "https://www.youtube.com$path"
                else -> null
            }

            else -> xPath.matchEntire(path)?.let { "https://x.com${it.groupValues[1]}" }
        }
    }

    private fun queryParam(uri: URI, name: String): String? =
        uri.rawQuery?.split('&')
            ?.firstOrNull { it.startsWith("$name=") }
            ?.substringAfter('=')
}
