package app.tapfetch.data

import android.content.Context
import androidx.core.content.edit
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLException
import com.yausername.youtubedl_android.YoutubeDLRequest
import java.io.File
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write
import org.json.JSONException

/** Sayfa çözülemediğinde veya indirilemediğinde, kullanıcıya gösterilecek nedenle birlikte. */
class PageException(val error: ResolveError, cause: Throwable? = null) : Exception(cause)

/**
 * Telefonda çalışan yt-dlp. Oturum açmaz, çerez kullanmaz; giriş veya DRM isteyen içerikte
 * [PageException] verir. Bütün işlevler iş parçacığını bloklar.
 */
class YtDlp(private val context: Context) {
    private val binaryLock = ReentrantReadWriteLock()
    private val preferences = context.getSharedPreferences("ytdlp", Context.MODE_PRIVATE)

    fun inspect(url: String, processId: String): PageMedia {
        prepare()
        return try {
            fetchInfo(url, processId)
        } catch (e: PageException) {
            // Siteler sık değişir: güncel sürüm yayınlanmışsa bir kez daha denenir.
            if (e.error in permanentErrors) throw e
            if (!update()) {
                // Güncelleme yoksa yalnızca nedeni bilinmeyen, geçici olabilecek hatalar yinelenir.
                if (e.error != ResolveError.PAGE_FAILED) throw e
                Thread.sleep(RETRY_DELAY_MS)
            }
            fetchInfo(url, processId)
        }
    }

    /** Seçilen biçimleri sırayla [directory] içine indirir; yarım kalmış dosyaları sürdürür. */
    fun download(
        media: PageMedia,
        directory: File,
        processId: String,
        onProgress: (downloaded: Long, total: Long) -> Unit,
    ): List<File> {
        val infoFile = File(directory, "info.json").apply { writeText(media.info.toString()) }
        val ids = listOfNotNull(media.choice.mainId, media.choice.audioId)
        // Biçim adıyla saklanan parça, yeniden denemede yalnızca aynı biçim seçilirse sürdürülür.
        val files = ids.map { File(directory, "${it.replace(Regex("\\W"), "_")}.media") }
        var finishedBytes = 0L
        ids.forEachIndexed { index, id ->
            val request = YoutubeDLRequest(emptyList())
                .addOption("--load-info-json", infoFile.path)
                .addOption("-f", id)
                .addOption("-o", files[index].path)
                .addOption("--no-mtime")
                .addOption("--fixup", "never")
                .addOption("--newline")
                .addOption("--retries", 10)
                .addOption(
                    "--progress-template",
                    "download:$PROGRESS_TAG %(progress.downloaded_bytes)s " +
                        "%(progress.total_bytes,progress.total_bytes_estimate)s",
                )
            run(request, processId) { line ->
                val (done, total) = parseProgress(line) ?: return@run
                val known = media.choice.totalBytes
                onProgress(finishedBytes + done, if (known > 0 || ids.size > 1) known else total)
            }
            if (!files[index].exists()) throw PageException(ResolveError.PAGE_FAILED)
            finishedBytes += files[index].length()
        }
        return files
    }

    fun cancel(processId: String) {
        YoutubeDL.destroyProcessById(processId)
    }

    private fun prepare() {
        try {
            YoutubeDL.init(context)
        } catch (e: YoutubeDLException) {
            throw PageException(ResolveError.PAGE_FAILED, e)
        }
        // Kitaplıkla gelen sürüm eskidir; ilk kullanımda ve sonra günde bir yenilenir.
        if (System.currentTimeMillis() - preferences.getLong(KEY_CHECKED, 0) > CHECK_INTERVAL_MS) update()
    }

    /** @return yeni bir sürüm kurulduysa true. */
    private fun update(): Boolean = try {
        // Süren bir indirme kullanırken yt-dlp dosyası değiştirilmez.
        val status = binaryLock.write {
            YoutubeDL.updateYoutubeDL(context, YoutubeDL.UpdateChannel.STABLE)
        }
        preferences.edit { putLong(KEY_CHECKED, System.currentTimeMillis()) }
        status == YoutubeDL.UpdateStatus.DONE
    } catch (e: YoutubeDLException) {
        false // Çevrimdışı veya GitHub'a ulaşılamıyor; eldeki sürümle devam edilir.
    }

    private fun fetchInfo(url: String, processId: String): PageMedia {
        val request = YoutubeDLRequest(url)
            .addOption("--dump-single-json")
            .addOption("--no-playlist")
            .addOption("--playlist-items", "1:10")
            .addOption("--no-warnings")
            .addOption("--socket-timeout", 20)
        val output = run(request, processId, null)
        return try {
            FormatPicker.parse(output)
        } catch (e: JSONException) {
            throw PageException(ResolveError.PAGE_FAILED, e)
        } ?: throw PageException(ResolveError.NO_VIDEO)
    }

    private fun run(request: YoutubeDLRequest, processId: String, onLine: ((String) -> Unit)?): String = try {
        binaryLock.read {
            YoutubeDL.execute(request, processId, false) { _, _, line -> onLine?.invoke(line) }.out
        }
    } catch (e: YoutubeDLException) {
        throw PageException(PageErrors.classify(e.message.orEmpty()), e)
    }

    private fun parseProgress(line: String): Pair<Long, Long>? {
        if (!line.contains(PROGRESS_TAG)) return null
        val parts = line.substringAfter(PROGRESS_TAG).trim().split(' ')
        val done = parts.getOrNull(0)?.toDoubleOrNull() ?: return null
        return done.toLong() to (parts.getOrNull(1)?.toDoubleOrNull()?.toLong() ?: -1)
    }

    private companion object {
        const val KEY_CHECKED = "update_checked"
        const val CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L
        const val RETRY_DELAY_MS = 3_000L
        const val PROGRESS_TAG = "@tapfetch"
        val permanentErrors = setOf(
            ResolveError.DRM_PROTECTED,
            ResolveError.NOT_FOUND,
            ResolveError.LINK_UNREACHABLE,
        )
    }
}

/** yt-dlp hata metnini kullanıcıya gösterilebilir bir nedene çevirir. */
object PageErrors {
    private val rules = listOf(
        "drm" to ResolveError.DRM_PROTECTED,
        "not a bot" to ResolveError.BOT_CHECK,
        "captcha" to ResolveError.BOT_CHECK,
        "sign in" to ResolveError.LOGIN_REQUIRED,
        "log in" to ResolveError.LOGIN_REQUIRED,
        "login" to ResolveError.LOGIN_REQUIRED,
        "--cookies" to ResolveError.LOGIN_REQUIRED,
        "private" to ResolveError.LOGIN_REQUIRED,
        "unsupported url" to ResolveError.NO_VIDEO,
        "no video" to ResolveError.NO_VIDEO,
        "no media" to ResolveError.NO_VIDEO,
        "resolve host" to ResolveError.LINK_UNREACHABLE,
        "no address associated" to ResolveError.LINK_UNREACHABLE,
        "timed out" to ResolveError.LINK_UNREACHABLE,
        "network is unreachable" to ResolveError.LINK_UNREACHABLE,
        "unavailable" to ResolveError.NOT_FOUND,
        "not available" to ResolveError.NOT_FOUND,
        "http error 404" to ResolveError.NOT_FOUND,
        "removed" to ResolveError.NOT_FOUND,
        "429" to ResolveError.RATE_LIMITED,
    )

    fun classify(message: String): ResolveError {
        val errors = message.lineSequence().filter { it.startsWith("ERROR") }.joinToString("\n").lowercase()
        return rules.firstOrNull { (text, _) -> text in errors }?.second ?: ResolveError.PAGE_FAILED
    }
}
