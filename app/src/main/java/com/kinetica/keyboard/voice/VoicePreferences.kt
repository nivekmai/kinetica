package com.kinetica.keyboard.voice

import android.content.Context
import android.content.SharedPreferences
import android.os.Build

object VoicePreferences {
    fun get(context: Context): SharedPreferences {
        val prefs = context.getSharedPreferences("voice", Context.MODE_PRIVATE)
        val changes = VoiceOptions.migration(prefs.all, PunctuationBackend.bundled)
        if (changes.isNotEmpty()) prefs.edit().apply {
            changes.forEach { (key, value) ->
                when (value) { is String -> putString(key, value); is Boolean -> putBoolean(key, value) }
            }
        }.apply()
        return prefs
    }
    fun read(prefs: SharedPreferences, engine: String? = null) = VoiceOptions.resolve(
        if (engine == null) prefs.all else prefs.all + (MoonshineModel.ENGINE_PREF to engine), PunctuationBackend.bundled,
        Build.VERSION.SDK_INT >= 33, LocalCleanup.available)
}
