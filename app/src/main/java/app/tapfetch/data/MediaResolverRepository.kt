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
    data class Failure(val error: ResolveError) : ResolveResult
}

enum class ResolveError {
    NO_LINK,
    INSECURE_LINK,
    UNSUPPORTED_LINK,
    NOT_MEDIA,
    LINK_UNREACHABLE,
    LINK_DENIED,
    API_NOT_CONFIGURED,
    DRM_PROTECTED,
    ACCESS_DENIED,
    NOT_FOUND,
    RATE_LIMITED,
    NETWORK,
    SERVER,
    INVALID_RESPONSE,
}

/**
 * Doğrudan medya bağlantılarını olduğu gibi kabul eder, uzantısızların türünü sunucuya sorar, sosyal platform bağlantılarını ise
 * kullanıcının tanımladığı yetkili API'ye sorar. Platformlara kendisi hiç istek atmaz.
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
        if (found.code !in 200..299) {
            return ResolveResult.Failure(
                when (found.code) {
                    401, 403, 451 -> ResolveError.LINK_DENIED
                    404, 410 -> ResolveError.NOT_FOUND
                    else -> ResolveError.LINK_UNREACHABLE
                },
            )
        }
        val name = found.fileName ?: LinkParser.lastSegment(uri)
        val mime = MediaTypes.resolveMime(found.contentType, name)
            ?: return ResolveResult.Failure(ResolveError.NOT_MEDIA)
        return ResolveResult.Success(ResolvedMedia(url, MediaTypes.safeFileName(name, mime), mime))
    }

    private suspend fun resolveWithApi(url: String): ResolveResult {
        val config = settings.load()
        val endpoint = ResolverEndpoint.normalize(config.endpoint)
            ?: return ResolveResult.Failure(ResolveError.API_NOT_CONFIGURED)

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
