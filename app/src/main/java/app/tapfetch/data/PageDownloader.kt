package app.tapfetch.data

import android.app.DownloadManager
import android.app.job.JobInfo
import android.app.job.JobScheduler
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import app.tapfetch.KeepAliveJob
import com.yausername.youtubedl_android.YoutubeDL
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/**
 * Video sayfalarını uygulama sürecinde indirir. Biten dosya sistemin indirme listesine eklenir;
 * tamamlanma bildirimi bu yüzden ek izin gerektirmez.
 */
class PageDownloader(
    private val context: Context,
    private val ytDlp: YtDlp,
    private val scope: CoroutineScope,
) {
    private val mutableTasks = MutableStateFlow<List<DownloadItem>>(emptyList())

    /** Süren ve başarısız olan işler; kimlikleri DownloadManager'la çakışmasın diye negatiftir. */
    val tasks = mutableTasks.asStateFlow()

    private val nextId = AtomicLong(-1)
    private val jobs = mutableMapOf<Long, Job>()
    private val slots = Semaphore(MAX_PARALLEL)

    fun start(url: String) {
        // Aynı link hâlâ iniyorsa ikinci kez başlatılmaz.
        if (tasks.value.any { it.url == url && it.isActive }) return
        val id = nextId.getAndDecrement()
        mutableTasks.update { list ->
            val item = DownloadItem(
                id = id, url = url, name = url.removePrefix("https://").removePrefix("www."),
                mimeType = "video/mp4", status = DownloadItem.Status.RESOLVING,
                downloadedBytes = 0, totalBytes = -1, reason = 0,
            )
            listOf(item) + list.filterNot { it.url == url }
        }
        keepProcessAlive()
        val job = scope.launch(Dispatchers.IO) { slots.withPermit { process(id, url) } }
        synchronized(jobs) { jobs[id] = job }
        job.invokeOnCompletion { synchronized(jobs) { jobs.remove(id) } }
    }

    fun remove(id: Long) {
        mutableTasks.update { list -> list.filterNot { it.id == id } }
        synchronized(jobs) { jobs[id] }?.cancel()
        scope.launch(Dispatchers.IO) { ytDlp.cancel(processId(id)) }
    }

    private suspend fun process(id: Long, url: String) {
        val directory = File(context.cacheDir, "page/${processId(id)}")
        try {
            directory.deleteRecursively()
            directory.mkdirs()
            runInterruptible { download(id, url, directory) }
            mutableTasks.update { list -> list.filterNot { it.id == id } }
        } catch (e: PageException) {
            Log.w(TAG, "Page failed: ${e.error}", e)
            fail(id, e.error)
        } catch (e: IOException) {
            Log.w(TAG, "Saving failed", e)
            fail(id, ResolveError.SAVE_FAILED)
        } catch (e: YoutubeDL.CanceledException) {
            // Kullanıcı iptal etti; satır zaten kaldırıldı.
        } finally {
            directory.deleteRecursively()
        }
    }

    /** Siteler medya adresini indirme sürerken geçersiz kılabilir; yeni adresle kalan yerden sürdürülür. */
    private fun download(id: Long, url: String, directory: File) {
        for (attempt in 1..MAX_ATTEMPTS) {
            val media = ytDlp.inspect(url, processId(id))
            try {
                return fetch(id, media, directory)
            } catch (e: PageException) {
                if (attempt == MAX_ATTEMPTS || e.error != ResolveError.PAGE_FAILED) throw e
                Log.w(TAG, "Attempt $attempt failed, resuming", e)
                Thread.sleep(RETRY_DELAY_MS)
            }
        }
    }

    private fun fetch(id: Long, media: PageMedia, directory: File) {
        val choice = media.choice
        val mime = MediaTypes.mimeFromName("x.${choice.extension}") ?: "video/mp4"
        val name = MediaTypes.safeFileName("${media.title.replace('/', ' ')}.${choice.extension}", mime)
        edit(id) {
            it.copy(
                name = name, mimeType = mime, status = DownloadItem.Status.RUNNING,
                totalBytes = choice.totalBytes,
            )
        }
        val files = ytDlp.download(media, directory, processId(id)) { done, total ->
            edit(id) { it.copy(downloadedBytes = done, totalBytes = total) }
        }
        edit(id) { it.copy(status = DownloadItem.Status.SAVING) }
        val result = if (choice.audioId != null || choice.needsRemux) {
            File(directory, "result.mp4").also { VideoMuxer.mux(files, it) }
        } else {
            files.single()
        }
        save(result, name, mime)
    }

    private fun save(file: File, name: String, mime: String) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, name)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("MediaStore rejected the file")
        try {
            (resolver.openOutputStream(uri) ?: throw IOException("No output stream")).use { output ->
                file.inputStream().use { it.copyTo(output, 256 * 1024) }
            }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: IOException) {
            resolver.delete(uri, null, null)
            throw e
        }
        val path = resolver.query(uri, arrayOf(MediaStore.MediaColumns.DATA), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
        if (path != null) addToSystemList(path, name, mime, file.length())
    }

    /** Listeye eklenemese bile dosya kaydedilmiş durumdadır. */
    @Suppress("DEPRECATION") // Bildirimi izin istemeden sistemin göstermesini sağlayan tek yol.
    private fun addToSystemList(path: String, name: String, mime: String, length: Long) {
        try {
            context.getSystemService(DownloadManager::class.java)
                .addCompletedDownload(name, name, true, mime, path, length, true)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Not added to the system list", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "Not added to the system list", e)
        }
    }

    private fun fail(id: Long, error: ResolveError) =
        edit(id) { it.copy(status = DownloadItem.Status.FAILED, error = error) }

    private fun edit(id: Long, change: (DownloadItem) -> DownloadItem) =
        mutableTasks.update { list -> list.map { if (it.id == id) change(it) else it } }

    /** Kullanıcı başka uygulamaya geçtiğinde Android'in süreci hemen dondurmasını önler. */
    private fun keepProcessAlive() {
        val job = JobInfo.Builder(1, ComponentName(context, KeepAliveJob::class.java))
            .setOverrideDeadline(0)
            .build()
        context.getSystemService(JobScheduler::class.java).schedule(job)
    }

    private fun processId(id: Long) = "page$id"

    private companion object {
        const val TAG = "TapFetch"
        const val MAX_PARALLEL = 2
        const val MAX_ATTEMPTS = 4
        const val RETRY_DELAY_MS = 2_000L
    }
}
