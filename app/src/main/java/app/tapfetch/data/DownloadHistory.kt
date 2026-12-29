package app.tapfetch.data

import android.app.DownloadManager
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.database.Cursor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext

data class DownloadItem(
    val id: Long,
    val url: String,
    val name: String,
    val mimeType: String,
    val status: Status,
    val downloadedBytes: Long,
    /** Sunucu boyutu bildirmediyse -1. */
    val totalBytes: Long,
    /** DownloadManager bekleme veya hata nedeni; sunucu hatalarında HTTP durum kodu. */
    val reason: Int,
    /** Uygulamanın kendi indirdiği sayfalarda hata nedeni. */
    val error: ResolveError? = null,
) {
    enum class Status { RESOLVING, PENDING, RUNNING, WAITING, SAVING, DONE, FAILED }

    val isActive get() = status != Status.DONE && status != Status.FAILED
}

/** Uygulamanın DownloadManager'daki kendi indirmeleri; ek izin gerektirmez. */
class DownloadHistory(context: Context) {
    private val manager = context.getSystemService(DownloadManager::class.java)

    fun observe(): Flow<List<DownloadItem>> = flow {
        while (currentCoroutineContext().isActive) {
            val items = query()
            emit(items)
            delay(if (items.any { it.isActive }) ACTIVE_POLL_MS else IDLE_POLL_MS)
        }
    }.distinctUntilChanged().flowOn(Dispatchers.IO)

    /** Etkin indirmeyi iptal eder; tamamlanmışsa dosyayı da siler. */
    suspend fun remove(id: Long) {
        withContext(Dispatchers.IO) { manager.remove(id) }
    }

    fun openIntent(item: DownloadItem): Intent? =
        manager.getUriForDownloadedFile(item.id)?.let { uri ->
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, item.mimeType)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

    fun shareIntent(item: DownloadItem): Intent? =
        manager.getUriForDownloadedFile(item.id)?.let { uri ->
            val send = Intent(Intent.ACTION_SEND)
                .setType(item.mimeType)
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            send.clipData = ClipData.newRawUri(item.name, uri)
            Intent.createChooser(send, null)
        }

    private fun query(): List<DownloadItem> {
        val cursor: Cursor = manager.query(DownloadManager.Query()) ?: return emptyList()
        return cursor.use {
            val id = it.getColumnIndexOrThrow(DownloadManager.COLUMN_ID)
            val url = it.getColumnIndexOrThrow(DownloadManager.COLUMN_URI)
            val title = it.getColumnIndexOrThrow(DownloadManager.COLUMN_TITLE)
            val mime = it.getColumnIndexOrThrow(DownloadManager.COLUMN_MEDIA_TYPE)
            val status = it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS)
            val done = it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val total = it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            val reason = it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON)
            buildList {
                while (it.moveToNext()) {
                    add(
                        DownloadItem(
                            id = it.getLong(id),
                            url = it.getString(url).orEmpty(),
                            name = it.getString(title).orEmpty(),
                            mimeType = it.getString(mime) ?: "*/*",
                            status = statusOf(it.getInt(status)),
                            downloadedBytes = it.getLong(done),
                            totalBytes = it.getLong(total),
                            reason = it.getInt(reason),
                        ),
                    )
                }
            }.sortedByDescending(DownloadItem::id)
        }
    }

    private fun statusOf(value: Int) = when (value) {
        DownloadManager.STATUS_RUNNING -> DownloadItem.Status.RUNNING
        DownloadManager.STATUS_PAUSED -> DownloadItem.Status.WAITING
        DownloadManager.STATUS_SUCCESSFUL -> DownloadItem.Status.DONE
        DownloadManager.STATUS_FAILED -> DownloadItem.Status.FAILED
        else -> DownloadItem.Status.PENDING
    }

    private companion object {
        const val ACTIVE_POLL_MS = 500L
        const val IDLE_POLL_MS = 1_500L
    }
}
