package com.kinetica.keyboard.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import com.kinetica.keyboard.R
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import ly.anoma.hex.speech.Whisper
import com.kinetica.keyboard.engine.KineticaConstants as K

/** Hex Android's native default decoder: capture a bounded clip, then decode after an explicit pause. */
class HexBackend(context: Context, private val language: String, private val diagnostic: VoiceDiagnostics?,
    private val source: Int, private val onReady: () -> Unit, private val onPreview: ((String) -> Unit)?, private val onDecoding: (Boolean) -> Unit,
    private val onResult: (String) -> Unit, private val onError: (Int, String) -> Unit) : AutoCloseable {
    companion object {
        const val available = true
        private val worker = Executors.newSingleThreadExecutor()
        private val previews = Executors.newSingleThreadExecutor()
        private val jobs = AtomicLong()
    }
    private val app = context.applicationContext
    private val handler = Handler(Looper.getMainLooper())
    private val job = jobs.incrementAndGet()
    private val captureLock = Any()
    @Volatile private var closed = false
    @Volatile private var finishing = false
    @Volatile private var nativeLoaded = false
    private var recorder: AudioRecord? = null
    private fun post(action: () -> Unit) { handler.post { if (!closed) action() } }
    fun start() { worker.execute { run() } }
    fun finish() {
        finishing = true
        synchronized(captureLock) { runCatching { recorder?.stop() } }
    }
    override fun close() {
        closed = true
        finish()
        if (nativeLoaded) Whisper.abort(job)
        handler.removeCallbacksAndMessages(null)
    }
    private fun run() {
        var handle = 0L
        var pcm: ShortArray? = null
        var trimmed: ShortArray? = null
        try {
            if (closed) return
            val model = File(HexModelStore.directory(app), HexModel.assets.single().name)
            // Verify again before native parsing, off the UI thread (private storage may have been damaged).
            model.inputStream().use { input ->
                MoonshineModel.copyVerified(input, object : java.io.OutputStream() { override fun write(b: Int) = Unit; override fun write(b: ByteArray, off: Int, len: Int) = Unit }, HexModel.assets.single()) { closed }
            }
            if (closed || finishing) { post { onResult("") }; return }
            val loadStart = System.nanoTime()
            handle = Whisper.load(app.assets, model.absolutePath)
            nativeLoaded = true
            check(handle != 0L) { "Hex could not load Whisper small" }
            val threads = Runtime.getRuntime().availableProcessors().coerceIn(1, 4)
            Whisper.threadPool(handle, threads, 0L)
            diagnostic?.event("hex_loaded", "duration_ms" to (System.nanoTime() - loadStart) / 1000000)
            if (closed || finishing) { post { onResult("") }; return }
            pcm = ShortArray(K.VOICE_SAMPLE_RATE * K.HEX_RECORD_SECONDS)
            val preview = onPreview?.let { callback ->
                HexPreview(previews, { speech ->
                    if (closed || finishing) null else {
                        val began = System.nanoTime()
                        val result = Whisper.decode(handle, true, speech, speech.size, threads,
                            HexAudio.language(language), false, null, -job)
                        diagnostic?.event("hex_preview_decode", "samples" to speech.size,
                            "duration_ms" to (System.nanoTime() - began) / 1000000)
                        result?.toString(Charsets.UTF_8)
                    }
                }, { text -> post { if (!finishing) callback(text) } })
            }
            val count = try {
                capture(pcm, preview).also { n ->
                    val atLimit = n == K.VOICE_SAMPLE_RATE * K.HEX_RECORD_SECONDS
                    post { onDecoding(atLimit) }
                }
            } finally {
                finishing = true
                if (preview != null) {
                    Whisper.abort(-job)
                    preview.drain()
                }
            }
            if (closed) return
            val limited = count == pcm.size
            val span = HexAudio.span(pcm, count)
            if (span == null) { post { onResult("") }; return }
            trimmed = pcm.copyOfRange(span.first, span.last + 1)
            val began = System.nanoTime()
            val bytes = Whisper.decode(handle, true, trimmed, trimmed.size, threads, HexAudio.language(language), false, null, job)
            if (closed) return
            check(bytes != null) { "Hex could not transcribe this recording" }
            val text = bytes.toString(Charsets.UTF_8).trim()
            diagnostic?.event("asr_results", "engine" to HexModel.ENGINE, "text" to text,
                "duration_ms" to (System.nanoTime() - began) / 1000000, "samples" to count,
                "kept_start" to span.first, "kept_end" to span.last + 1, "recording_limit" to limited)
            post { onResult(text) }
        } catch (error: Exception) {
            post { onError(R.string.voice_hex_error, error.message.orEmpty()) }
        } catch (error: LinkageError) {
            post { onError(R.string.voice_hex_error, error.message.orEmpty()) }
        } finally {
            finish()
            if (handle != 0L) Whisper.free(handle)
            pcm?.fill(0); trimmed?.fill(0)
        }
    }
    @SuppressLint("MissingPermission") // VoiceSession checks the runtime grant.
    private fun capture(pcm: ShortArray, preview: HexPreview?): Int {
        val audio = synchronized(captureLock) {
            if (closed || finishing) return 0
            val minimum = AudioRecord.getMinBufferSize(K.VOICE_SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
            check(minimum > 0)
            AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
                .setAudioFormat(AudioFormat.Builder().setSampleRate(K.VOICE_SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                .setBufferSizeInBytes(maxOf(minimum * 2, K.VOICE_AUDIO_BUFFER_BYTES)).build().also {
                    try { check(it.state == AudioRecord.STATE_INITIALIZED); it.startRecording()
                        check(it.recordingState == AudioRecord.RECORDSTATE_RECORDING)
                    } catch (error: Exception) { it.release(); throw error }
                    recorder = it
                }
        }
        var count = 0
        var chunk = 0L
        try {
            post(onReady)
            while (!closed && !finishing && count < pcm.size) {
                val n = audio.read(pcm, count, minOf(K.HEX_FRAME_SAMPLES, pcm.size - count))
                if (n <= 0) { check(closed || finishing) { "Microphone capture failed: $n" }; break }
                if (diagnostic != null) {
                    val bytes = ByteArray(n * 2)
                    for (i in 0 until n) { bytes[i * 2] = pcm[count + i].toByte(); bytes[i * 2 + 1] = (pcm[count + i].toInt() shr 8).toByte() }
                    diagnostic.audio(source, ++chunk, bytes, bytes.size, android.os.SystemClock.elapsedRealtimeNanos())
                }
                count += n
                if (count < pcm.size) preview?.offer(pcm, count)
            }
        } finally {
            synchronized(captureLock) { runCatching { audio.stop() }; audio.release(); recorder = null }
            diagnostic?.event("audio_closed", "source" to source)
        }
        return count
    }
}
