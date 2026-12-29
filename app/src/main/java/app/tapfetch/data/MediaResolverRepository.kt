package app.tapfetch.data

import java.io.IOException
import java.net.URI
import kotlinx.coroutines.CancellationException
import org.json.JSONException
import org.json.JSONObject

/** Paylaşılan metni indirilebilir, herkese açık bir medya dosyasına dönüştürür. */
interface MediaResolverRepository {
    suspend fun resolve(sharedText: String): ResolveResult
}

data class ResolvedMedia(val url: String, val fileName: String, val mimeType: String)

sealed interface ResolveResult {
    data class Success(val media: ResolvedMedia) : ResolveResult
    /** Medya adresi bilinmeyen sayfa; içindeki videoyu [PageDownloader] bulur. */
    data class Page(val url: String) : ResolveResult
    data class Failure(val error: ResolveError) : ResolveResult
}

enum class ResolveError {
    NO_LINK,
    INSECURE_LINK,
    UNSUPPORTED_LINK,
    NOT_MEDIA,
    LINK_UNREACHABLE,
    LOGIN_REQUIRED,
    BOT_CHECK,
    NO_VIDEO,
    PAGE_FAILED,
    SAVE_FAILED,
    DRM_PROTECTED,
    ACCESS_DENIED,
    NOT_FOUND,
    RATE_LIMITED,
    NETWORK,
    SERVER,
    INVALID_RESPONSE,
}

/**
 * Doğrudan medya bağlantılarını olduğu gibi kabul eder, uzantısızların türünü sunucuya sorar.
 * Sosyal platform bağlantılarını, tanımlıysa kullanıcının API'sine sorar; değilse sayfa sayar.
 */
class DefaultMediaResolverRepository(
    private val settings: SettingsSource,
    private val api: ResolverApi,
    private val probe: LinkProbe,
) : MediaResolverRepository {

    override suspend fun resolve(sharedText: String): ResolveResult =
        when (val link = LinkParser.parse(sharedText)) {
            is ParsedLink.Direct -> ResolveResult.Success(link.media)
            is ParsedLink.Social -> resolveWithApi(link.url)
            is ParsedLink.Unknown -> resolveByProbing(link.uri)
            is ParsedLink.Invalid -> ResolveResult.Failure(link.error)
        }

    private suspend fun resolveByProbing(uri: URI): ResolveResult {
        val url = uri.toASCIIString()
        val found = try {
            probe.probe(url)
        } catch (e: IOException) {
            return ResolveResult.Failure(ResolveError.LINK_UNREACHABLE)
        }
        if (found.code == 404 || found.code == 410) return ResolveResult.Failure(ResolveError.NOT_FOUND)
        // Bazı siteler basit istekleri reddeder ama sayfaları yine de çözülebilir.
        val isPage = found.contentType == null || found.contentType.startsWith("text/html", ignoreCase = true)
        if (found.code !in 200..299 || isPage) return ResolveResult.Page(url)
        val name = found.fileName ?: LinkParser.lastSegment(uri)
        val mime = MediaTypes.resolveMime(found.contentType, name)
            ?: return ResolveResult.Failure(ResolveError.NOT_MEDIA)
        return ResolveResult.Success(ResolvedMedia(url, MediaTypes.safeFileName(name, mime), mime))
    }

    private suspend fun resolveWithApi(url: String): ResolveResult {
        val config = settings.load()
        val endpoint = ResolverEndpoint.normalize(config.endpoint)
            ?: return ResolveResult.Page(url)

        val response = try {
            api.resolve(endpoint, config.apiKey, url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            return ResolveResult.Failure(ResolveError.NETWORK)
        }

        return when (response.code) {
            in 200..299 -> parseBody(response.body)
            401, 403, 451 -> ResolveResult.Failure(ResolveError.ACCESS_DENIED)
            404, 410 -> ResolveResult.Failure(ResolveError.NOT_FOUND)
            429 -> ResolveResult.Failure(ResolveError.RATE_LIMITED)
            else -> ResolveResult.Failure(ResolveError.SERVER)
        }
    }

    private fun parseBody(body: String): ResolveResult {
        val invalid = ResolveResult.Failure(ResolveError.INVALID_RESPONSE)
        return try {
            val json = JSONObject(body)
            // Alan yoksa getBoolean hata verir: DRM durumu bilinmeyen içerik indirilmez.
            if (json.getBoolean("isDrmProtected")) {
                return ResolveResult.Failure(ResolveError.DRM_PROTECTED)
            }
            val uri = LinkParser.httpsUriOrNull(json.getString("directMediaUrl")) ?: return invalid
            val urlName = LinkParser.lastSegment(uri)
            val name = json.stringOrNull("fileName") ?: urlName
            val mime = MediaTypes.resolveMime(json.stringOrNull("mimeType"), name, urlName)
                ?: return invalid
            ResolveResult.Success(
                ResolvedMedia(uri.toASCIIString(), MediaTypes.safeFileName(name, mime), mime),
            )
        } catch (e: JSONException) {
            invalid
        }
    }

    private fun JSONObject.stringOrNull(key: String): String? =
        if (isNull(key)) null else getString(key).takeIf { it.isNotBlank() }
}
