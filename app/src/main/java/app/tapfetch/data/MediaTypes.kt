package app.tapfetch.data

/** Dosya uzantısı, MIME türü ve güvenli dosya adı kuralları. */
object MediaTypes {
    // Bir MIME türü için ilk sıradaki uzantı tercih edilir.
    private val mimeByExtension = linkedMapOf(
        "mp4" to "video/mp4",
        "m4v" to "video/mp4",
        "webm" to "video/webm",
        "mov" to "video/quicktime",
        "mkv" to "video/x-matroska",
        "3gp" to "video/3gpp",
        "jpg" to "image/jpeg",
        "jpeg" to "image/jpeg",
        "png" to "image/png",
        "webp" to "image/webp",
        "gif" to "image/gif",
        "heic" to "image/heic",
        "avif" to "image/avif",
        "mp3" to "audio/mpeg",
        "m4a" to "audio/mp4",
        "ogg" to "audio/ogg",
        "wav" to "audio/wav",
    )
    private val mimePattern = Regex("(?:video|image|audio)/[a-z0-9.+-]+")
    private val unsafeCharacters = Regex("""[\p{Cc}\p{Cf}<>:"/\\|?*.%]+""")
    private const val MAX_BASE_LENGTH = 60

    fun mimeFromName(name: String): String? = mimeByExtension[extensionOf(name)]

    /** Medya olmayan türlerde null döner; belirsiz türler dosya adından çıkarılır. */
    fun resolveMime(declared: String?, vararg names: String): String? {
        val mime = declared?.substringBefore(';')?.trim()?.lowercase()
        if (mime.isNullOrEmpty() || mime == "application/octet-stream") {
            return names.firstNotNullOfOrNull(::mimeFromName)
        }
        return mime.takeIf(mimePattern::matches)
    }

    /** Yol ayırıcılarını ve sahte uzantıları temizler; uzantıyı MIME türüyle uyumlu tutar. */
    fun safeFileName(rawName: String, mimeType: String): String {
        val leaf = rawName.substringAfterLast('/').substringAfterLast('\\')
        val nameMime = mimeFromName(leaf)
        val base = (if (nameMime != null) leaf.substringBeforeLast('.') else leaf)
            .replace(unsafeCharacters, "_")
            .trim(' ', '_')
            .take(MAX_BASE_LENGTH)
            .trimEnd { it.isHighSurrogate() || it == ' ' }
            .ifEmpty { "medya" }
        val extension = if (nameMime == mimeType) {
            extensionOf(leaf)
        } else {
            mimeByExtension.entries.firstOrNull { it.value == mimeType }?.key
        }
        return if (extension == null) base else "$base.$extension"
    }

    private fun extensionOf(name: String) = name.substringAfterLast('.', "").lowercase()
}
