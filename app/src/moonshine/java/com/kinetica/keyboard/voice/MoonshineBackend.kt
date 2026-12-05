package com.kinetica.keyboard.voice

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Handler
import android.os.Looper
import ai.moonshine.voice.JNI
import ai.moonshine.voice.TranscriberOption
import com.kinetica.keyboard.R
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import com.kinetica.keyboard.engine.KineticaConstants as K

/** One serialized native stream. Capture never waits for inference; overload is explicit, never silent loss. */
class MoonshineBackend(
    context: Context,
    private val diagnostic: VoiceDiagnostics?,
    private val source: Int,
    private val onReady: () -> Unit,
    private val onText: (List<MoonshineTranscript.Update>) -> Unit,
    private val onFinished: () -> Unit,
    private val onError: (Int, String) -> Unit,
) : AutoCloseable {
    companion object {
        const val available = true
        // Serializes native model lifetime across keyboard sessions, including slow cancellation/load.
        private val worker = Executors.newSingleThreadExecutor()
    }
    private val directory = MoonshineModelStore.directory(context).absolutePath
    private val handler = Handler(Looper.getMainLooper())
    private val queue = ArrayBlockingQueue<FloatArray>(K.MOONSHINE_AUDIO_QUEUE_CHUNKS)
    private val captureLock = Any()
    @Volatile private var closed = false
    @Volatile private var finishing = false
    @Volatile private var captureEnded = false
    @Volatile private var captureError: String? = null
    private var recorder: AudioRecord? = null
    private fun post(action: () -> Unit) { handler.post { if (!closed) action() } }

    fun start() { worker.execute { runStream() } }
    fun finish() {
        finishing = true
        synchronized(captureLock) { runCatching { recorder?.stop() } }
    }
    override fun close() {
        closed = true
        finish()
        handler.removeCallbacksAndMessages(null)
    }
    private fun checkResult(code: Int) { check(code >= 0) { "Moonshine error $code" } }

    private fun runStream() {
        var model = -1
        var stream = -1
        var capture: Thread? = null
        try {
            if (closed || finishing) return
            JNI.ensureLibraryLoaded()
            val started = System.nanoTime()
            model = JNI.moonshineLoadTranscriberFromFiles(directory, JNI.MOONSHINE_MODEL_ARCH_MEDIUM_STREAMING,
                arrayOf(TranscriberOption("transcription_interval", K.MOONSHINE_UPDATE_SECONDS.toString())))
            checkResult(model)
            diagnostic?.event("moonshine_loaded", "duration_ms" to (System.nanoTime() - started) / 1000000)
            if (closed || finishing) return
            stream = JNI.moonshineCreateStream(model, 0)
            checkResult(stream)
            checkResult(JNI.moonshineStartStream(model, stream))
            val transcript = MoonshineTranscript()
            fun publish(force: Boolean = false): Double {
                val start = System.nanoTime()
                val result = JNI.moonshineTranscribeStream(model, stream, if (force) JNI.MOONSHINE_FLAG_FORCE_UPDATE else 0)
                    ?: error("No transcript returned")
                diagnostic?.event("moonshine_decode", "duration_ms" to (System.nanoTime() - start) / 1000000,
                    "queued_chunks" to queue.size, "forced" to force)
                val updates = transcript.accept(result.lines.map { MoonshineTranscript.Line(it.id, it.text.orEmpty(), it.isComplete) })
                for (update in updates) {
                    diagnostic?.event(if (update.complete) "asr_segment" else "asr_partial",
                        "engine" to MoonshineModel.MEDIUM, "text" to update.text)
                }
                // A native snapshot is one editor transaction: never remove the next partial
                // between posting a final sentence and posting the next sentence's hypothesis.
                if (updates.isNotEmpty()) post { onText(updates) }
                return (System.nanoTime() - start) / 1e9
            }
            capture = startCapture()
            if (capture == null) return
            post(onReady)
            var samples = 0
            var nextUpdateSamples = (K.VOICE_SAMPLE_RATE * K.MOONSHINE_UPDATE_SECONDS).toInt()
            while (!closed) {
                val audio = queue.poll(K.MOONSHINE_QUEUE_POLL_MS, TimeUnit.MILLISECONDS)
                if (audio != null) {
                    checkResult(JNI.moonshineAddAudioToStream(model, stream, audio, K.VOICE_SAMPLE_RATE, 0))
                    samples += audio.size
                    if (samples >= nextUpdateSamples) {
                        // A slow pass must earn enough new audio before the next one; otherwise
                        // fixed twice-per-second decoding falls progressively behind the speaker.
                        val seconds = publish().coerceIn(K.MOONSHINE_UPDATE_SECONDS, K.MOONSHINE_MAX_UPDATE_SECONDS)
                        nextUpdateSamples = (K.VOICE_SAMPLE_RATE * seconds).toInt()
                        samples = 0
                    }
                }
                captureError?.let { error(it) }
                if (captureEnded && queue.isEmpty()) break
            }
            if (!closed) {
                checkResult(JNI.moonshineStopStream(model, stream))
                publish(force = true)
            }
        } catch (error: Exception) {
            diagnostic?.event("moonshine_error", "type" to error.javaClass.simpleName, "message" to error.message)
            post { onError(if (captureError == "queue_overflow") R.string.voice_moonshine_overload else R.string.voice_moonshine_error,
                error.message.orEmpty()) }
        } catch (error: LinkageError) {
            post { onError(R.string.voice_moonshine_error, error.message.orEmpty()) }
        } finally {
            finish()
            // AudioRecord.stop unblocks read; only the capture thread releases the recorder.
            capture?.join()
            queue.clear()
            if (stream >= 0 && model >= 0) JNI.moonshineFreeStream(model, stream)
            if (model >= 0) JNI.moonshineFreeTranscriber(model)
            post(onFinished)
        }
    }

    @SuppressLint("MissingPermission") // VoiceSession checks permission before start.
    private fun startCapture(): Thread? = synchronized(captureLock) {
        if (closed || finishing) return@synchronized null
        val minimum = AudioRecord.getMinBufferSize(K.VOICE_SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        check(minimum > 0)
        val audio = AudioRecord.Builder().setAudioSource(MediaRecorder.AudioSource.VOICE_RECOGNITION)
            .setAudioFormat(AudioFormat.Builder().setSampleRate(K.VOICE_SAMPLE_RATE).setChannelMask(AudioFormat.CHANNEL_IN_MONO)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
            .setBufferSizeInBytes(maxOf(minimum * 2, K.VOICE_AUDIO_BUFFER_BYTES)).build()
        try {
            check(audio.state == AudioRecord.STATE_INITIALIZED)
            audio.startRecording()
            check(audio.recordingState == AudioRecord.RECORDSTATE_RECORDING)
        } catch (error: Exception) { audio.release(); throw error }
        recorder = audio
        Thread({
            val pcm = ShortArray(K.VOICE_AUDIO_CHUNK_BYTES / 2)
            var chunk = 0L
            try {
                android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_AUDIO)
                while (!closed && !finishing) {
                    val count = audio.read(pcm, 0, pcm.size)
                    if (count <= 0) {
                        if (!closed && !finishing) error("Audio capture ended: $count")
                        break
                    }
                    val bytes = ByteArray(count * 2)
                    val floats = FloatArray(count)
                    for (i in 0 until count) {
                        bytes[i * 2] = pcm[i].toByte()
                        bytes[i * 2 + 1] = (pcm[i].toInt() shr 8).toByte()
                        floats[i] = pcm[i] / 32768f
                    }
                    diagnostic?.audio(source, ++chunk, bytes, bytes.size, android.os.SystemClock.elapsedRealtimeNanos())
                    if (!queue.offer(floats)) { captureError = "queue_overflow"; break }
                }
            } catch (error: Exception) {
                if (!closed && !finishing) captureError = error.message ?: "audio_error"
            } finally {
                synchronized(captureLock) {
                    runCatching { audio.stop() }; audio.release(); recorder = null
                }
                pcm.fill(0)
                captureEnded = true
                diagnostic?.event("audio_closed", "source" to source)
            }
        }, "Kinetica-Moonshine-audio").apply { start() }
    }
}
