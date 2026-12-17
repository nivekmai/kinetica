package com.kinetica.keyboard.voice

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*
import com.kinetica.keyboard.R

/** Optional text-only LLM pass, with its own model management and prompt editor. */
class VoiceCleanupSettingsActivity : Activity() {
    private val prefs by lazy { VoicePreferences.get(this) }
    private val engine by lazy { intent.getStringExtra(MoonshineModel.ENGINE_PREF) ?: VoicePreferences.read(prefs).engine }
    private lateinit var automatic: Switch
    private lateinit var blockedHint: TextView
    private var refreshing = false
    private lateinit var ui: VoiceSettingsUi
    private lateinit var status: TextView
    private lateinit var wifi: Switch
    private lateinit var importButton: Button
    private lateinit var removeButton: Button
    private lateinit var cancelButton: Button
    private lateinit var instructions: Button
    private val modelButtons = mutableListOf<Pair<VoiceModel, Button>>()
    private val handler = Handler(Looper.getMainLooper())
    private val poll = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 1000) }
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.voice_settings_cleanup)
        ui = VoiceSettingsUi(this)
        val root = ui.root
        val options = VoicePreferences.read(prefs, engine)
        ui.heading(root, R.string.voice_settings_cleanup)
        ui.label(root).text = getString(R.string.voice_settings_cleanup_engine,
            getString(if (options.hex) R.string.voice_engine_hex else if (options.moonshine) R.string.voice_engine_moonshine else R.string.voice_engine_google))
        ui.label(root, R.string.voice_settings_cleanup_hint)
        automatic = ui.toggle(root, R.string.voice_settings_cleanup_enable, options.automaticCleanup) {
            if (!refreshing) {
                prefs.edit().putBoolean(VoiceOptions.cleanupKey(engine), it).apply()
                LocalCleanup.cancel(); refresh()
            }
        }
        blockedHint = ui.label(root, R.string.voice_settings_cleanup_blocked)
        if (!LocalCleanup.available) ui.label(root, R.string.voice_llm_not_built)
        instructions = ui.button(root, R.string.voice_instructions) {
            startActivity(Intent(this, CleanupInstructionsActivity::class.java))
        }
        ui.heading(root, R.string.voice_settings_cleanup_model)
        ui.label(root, R.string.voice_settings_cleanup_model_hint)
        status = ui.label(root)
        wifi = ui.toggle(root, R.string.voice_wifi_only, prefs.getBoolean(VoiceOptions.WIFI, true)) {
            prefs.edit().putBoolean(VoiceOptions.WIFI, it).apply()
        }
        ui.label(root, R.string.voice_model_storage)
        VoiceModels.all.forEachIndexed { index, model ->
            ui.label(root).apply { text = model.name; textSize = 18f }
            ui.label(root, if (index == 0) R.string.voice_model_large else R.string.voice_model_small)
            modelButtons.add(model to ui.button(root, R.string.voice_download) {
                if (VoiceModelStore.file(this, model).isFile) VoiceModelStore.select(this, model)
                else VoiceModelStore.download(this, model, prefs.getBoolean(VoiceOptions.WIFI, true))
                refresh()
            })
            ui.button(root, R.string.voice_model_license) {
                try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(model.page))) }
                catch (_: android.content.ActivityNotFoundException) { }
            }
        }
        cancelButton = ui.button(root, R.string.voice_cancel_download) { VoiceModelStore.cancel(this); refresh() }
        importButton = ui.button(root, R.string.voice_import_model) {
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            }, 2)
        }
        removeButton = ui.button(root, R.string.voice_remove_model) { VoiceModelStore.removeActive(this); refresh() }
        ui.button(root, R.string.voice_done) { finish() }
        ui.install()
    }
    private fun refresh() {
        val progress = VoiceModelStore.progress(this)
        val busy = VoiceModelStore.busy(this)
        val active = VoiceModelStore.active(this)
        status.text = if (!LocalCleanup.available) getString(R.string.voice_llm_not_built)
            else progress ?: if (active.isFile) getString(R.string.voice_settings_active_model,
                VoiceModels.all.firstOrNull { VoiceModelStore.file(this, it) == active }?.name ?: getString(R.string.voice_settings_imported_model))
            else getString(R.string.voice_model_needed)
        for ((model, button) in modelButtons) {
            val file = VoiceModelStore.file(this, model)
            val selected = file.isFile && file == active
            button.setText(when {
                selected -> R.string.voice_model_selected
                file.isFile -> R.string.voice_use_model
                else -> R.string.voice_download
            })
            button.isEnabled = LocalCleanup.available && !busy && !selected
        }
        val options = VoicePreferences.read(prefs, engine)
        refreshing = true
        automatic.isChecked = options.automaticCleanup
        automatic.isEnabled = options.cleanupAvailable
        refreshing = false
        ui.visible(blockedHint, options.modelOutputOnly)
        ui.visible(instructions, options.automaticCleanup)
        importButton.isEnabled = LocalCleanup.available && !busy
        ui.visible(removeButton, active.isFile); removeButton.isEnabled = !busy
        ui.visible(cancelButton, busy)
        wifi.isEnabled = !busy && !MoonshineModelStore.busy(this) && !HexModelStore.busy(this)
    }
    override fun onResume() { super.onResume(); handler.post(poll) }
    override fun onPause() { handler.removeCallbacks(poll); super.onPause() }
    @Deprecated("Uses the platform document picker for a local copy")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 2 && resultCode == RESULT_OK) data?.data?.let { VoiceModelStore.import(this, it) }
        refresh()
    }
}
