package app.medya.data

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

    /** @return kuyruğa alınan dosyanın adı; sistem isteği reddederse null. */
    suspend fun enqueue(media: ResolvedMedia): String? = withContext(Dispatchers.IO) {
        val fileName = uniqueName(media.fileName)
        try {
            val request = DownloadManager.Request(media.url.toUri())
                .setTitle(fileName)
                .setMimeType(media.mimeType)
                .setNotificationVisibility(
                    DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED,
                )
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            context.getSystemService(DownloadManager::class.java).enqueue(request)
            fileName
        } catch (e: IllegalArgumentException) {
            null // DownloadManager kullanıcı tarafından devre dışı bırakılmış.
        } catch (e: IllegalStateException) {
            null // Paylaşılan depolama bağlı değil.
        } catch (e: SecurityException) {
            null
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
