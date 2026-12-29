package app.tapfetch.data

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer

/** Akışları yeniden kodlamadan tek MP4 dosyasında toplar. */
object VideoMuxer {
    private const val MIN_BUFFER_BYTES = 4 * 1024 * 1024

    /** @throws IOException kaynaklar okunamazsa veya MP4'e yazılamazsa. */
    fun mux(sources: List<File>, output: File) {
        val tracks = mutableListOf<Track>()
        var muxer: MediaMuxer? = null
        try {
            muxer = MediaMuxer(output.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            for (source in sources) addTracks(source, muxer, tracks)
            if (tracks.isEmpty()) throw IOException("No audio or video track")
            muxer.start()
            copySamples(muxer, tracks)
            muxer.stop()
        } catch (e: IllegalStateException) {
            throw IOException(e)
        } catch (e: IllegalArgumentException) {
            throw IOException(e)
        } finally {
            tracks.forEach { it.extractor.release() }
            muxer?.release()
        }
    }

    private fun addTracks(source: File, muxer: MediaMuxer, tracks: MutableList<Track>) {
        val count = MediaExtractor().run {
            try {
                setDataSource(source.path)
                trackCount
            } finally {
                release()
            }
        }
        // Her iz kendi okuyucusunu kullanır; böylece izler zamana göre sıralanabilir.
        for (index in 0 until count) {
            val extractor = MediaExtractor().apply { setDataSource(source.path) }
            val format = extractor.getTrackFormat(index)
            val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
            if (!mime.startsWith("video/") && !mime.startsWith("audio/")) {
                extractor.release()
                continue
            }
            extractor.selectTrack(index)
            val size = if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE)
            } else {
                0
            }
            val track = Track(extractor, size)
            tracks += track
            track.outputIndex = muxer.addTrack(format)
        }
    }

    private fun copySamples(muxer: MediaMuxer, tracks: List<Track>) {
        val buffer = ByteBuffer.allocateDirect(maxOf(MIN_BUFFER_BYTES, tracks.maxOf { it.maxSampleBytes }))
        val info = MediaCodec.BufferInfo()
        // Bazı akışlar sıfırdan önce başlar; MediaMuxer kabul etsin diye bütün izler birlikte kaydırılır.
        val shift = -minOf(0L, tracks.mapNotNull { it.nextTime }.minOrNull() ?: 0L)
        while (true) {
            val track = tracks.filter { it.nextTime != null }.minByOrNull { it.nextTime!! } ?: break
            val extractor = track.extractor
            val size = extractor.readSampleData(buffer, 0)
            val isKeyFrame = extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0
            info.set(
                0, size, maxOf(0L, extractor.sampleTime + shift),
                if (isKeyFrame) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0,
            )
            muxer.writeSampleData(track.outputIndex, buffer, info)
            track.advance()
        }
        if (tracks.any { it.isEmpty }) throw IOException("A track has no samples")
    }

    private class Track(val extractor: MediaExtractor, val maxSampleBytes: Int) {
        var outputIndex = -1
        var isEmpty = true
            private set

        /** Sıradaki örneğin zamanı; iz bittiğinde null. Zaman negatif olabilir. */
        var nextTime: Long? = readTime()
            private set

        fun advance() {
            isEmpty = false
            extractor.advance()
            nextTime = readTime()
        }

        private fun readTime() = if (extractor.sampleTrackIndex < 0) null else extractor.sampleTime
    }
}
