package ly.anoma.hex.speech

import android.content.res.AssetManager

/** JNI interface to the pinned MIT-licensed Hex Android wrapper; see third_party/hex-speech. */
internal object Whisper {
    init { System.loadLibrary("hexspeech") }
    external fun load(assets: AssetManager, file: String?): Long
    external fun free(handle: Long)
    external fun decode(handle: Long, small: Boolean, pcm: ShortArray, count: Int, threads: Int,
                        language: String, translate: Boolean, prompt: String?, job: Long): ByteArray?
    external fun abort(job: Long)
    external fun threadPool(handle: Long, threads: Int, fastCores: Long): Boolean
}
