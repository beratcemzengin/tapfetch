package app.tapfetch.data

import android.app.DownloadManager
import android.content.Context
import android.os.Environment
import androidx.core.net.toUri
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Dosyayı sistemin DownloadManager servisiyle, depolama izni olmadan Downloads'a indirir. */
class MediaDownloader(private val context: Context) {

    /** @return sistem isteği kabul ettiyse true. */
    suspend fun enqueue(media: ResolvedMedia): Boolean = withContext(Dispatchers.IO) {
        try {
            val request = DownloadManager.Request(media.url.toUri())
                .setTitle(media.fileName)
                .setMimeType(media.mimeType)
                .setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED,
                )
                .setDestinationInExternalPublicDir(
                    Environment.DIRECTORY_DOWNLOADS,
                    uniqueName(media.fileName),
                )
            context.getSystemService(DownloadManager::class.java).enqueue(request)
            true
        } catch (e: IllegalArgumentException) {
            false // DownloadManager kullanıcı tarafından devre dışı bırakılmış.
        } catch (e: IllegalStateException) {
            false // Paylaşılan depolama bağlı değil.
        } catch (e: SecurityException) {
            false
        }
    }

    /** Başka uygulamalara ait aynı adlı dosyaları göremediğimiz için ada zaman damgası eklenir. */
    private fun uniqueName(name: String): String {
        val stamp = LocalDateTime.now().format(timestamp)
        val base = name.substringBeforeLast('.')
        val extension = name.substringAfterLast('.', "")
        return if (extension.isEmpty()) "${base}_$stamp" else "${base}_$stamp.$extension"
    }

    private companion object {
        val timestamp: DateTimeFormatter =
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss", java.util.Locale.ROOT)
    }
}
