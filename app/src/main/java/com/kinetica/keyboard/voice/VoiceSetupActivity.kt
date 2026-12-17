package com.kinetica.keyboard.voice

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.*
import com.kinetica.keyboard.R

/** Recognition first; only effective formatting choices are shown for the selected engine. */
class VoiceSetupActivity : Activity() {
    private val prefs by lazy { VoicePreferences.get(this) }
    private lateinit var ui: VoiceSettingsUi
    private var scroll: ScrollView? = null
    private var advancedExpanded = false
    private lateinit var permissionBox: LinearLayout
    private var moonshineStatus: TextView? = null
    private var moonshineDownload: Button? = null
    private var moonshineCancel: Button? = null
    private var moonshineWifi: Switch? = null
    private var hexStatus: TextView? = null
    private var hexDownload: Button? = null
    private var hexCancel: Button? = null
    private var hexWifi: Switch? = null
    private lateinit var hexBackground: LinearLayout
    private lateinit var hexBackgroundStatus: TextView
    private lateinit var cleanupSummary: TextView
    private lateinit var moonshineBackground: LinearLayout
    private lateinit var moonshineBackgroundStatus: TextView
    private lateinit var downloadStatus: TextView
    private lateinit var manageDownload: Button
    private val handler = Handler(Looper.getMainLooper())
    private val poll = object : Runnable {
        override fun run() { refresh(); handler.postDelayed(this, 1000) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = getString(R.string.voice_setup)
        advancedExpanded = savedInstanceState?.getBoolean("advanced") ?: false
        // Retain the old activity-scoped download preference, now shared with the cleanup page.
        if (!prefs.contains(VoiceOptions.WIFI)) prefs.edit().putBoolean(VoiceOptions.WIFI,
            getPreferences(MODE_PRIVATE).getBoolean("wifi", true)).apply()
        render()
    }

    private fun showCleanup() {
        startActivity(Intent(this, VoiceCleanupSettingsActivity::class.java)
            .putExtra(MoonshineModel.ENGINE_PREF, VoicePreferences.read(prefs).engine))
    }
    private fun render() {
        val offset = scroll?.scrollY ?: 0
        val options = VoicePreferences.read(prefs)
        ui = VoiceSettingsUi(this)
        val root = ui.root
        ui.label(root, R.string.voice_settings_session_hint)
        permissionBox = ui.column(root)
        ui.label(permissionBox, R.string.voice_settings_permission)
        ui.button(permissionBox, R.string.voice_grant_permission) { requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1) }

        ui.heading(root, R.string.voice_recognition_engine)
        ui.choices(root, listOf(MoonshineModel.GOOGLE to R.string.voice_engine_google,
            MoonshineModel.MEDIUM to R.string.voice_engine_moonshine, HexModel.ENGINE to R.string.voice_engine_hex), options.engine) { engine ->
            prefs.edit().putString(MoonshineModel.ENGINE_PREF, engine).apply()
            render()
        }.apply {
            findViewWithTag<RadioButton>(MoonshineModel.MEDIUM).isEnabled = MoonshineBackend.available
            findViewWithTag<RadioButton>(HexModel.ENGINE).isEnabled = HexBackend.available
        }
        moonshineStatus = null; moonshineDownload = null; moonshineCancel = null; moonshineWifi = null
        hexStatus = null; hexDownload = null; hexCancel = null; hexWifi = null
        if (options.hex) {
            ui.label(root, R.string.voice_hex_hint)
            ui.toggle(root, R.string.voice_hex_live, prefs.getBoolean(HexModel.LIVE_PREF, false)) {
                prefs.edit().putBoolean(HexModel.LIVE_PREF, it).apply()
            }
            ui.label(root, R.string.voice_hex_live_hint)
            hexStatus = ui.label(root)
            hexWifi = ui.toggle(root, R.string.voice_wifi_only, prefs.getBoolean(VoiceOptions.WIFI, true)) {
                prefs.edit().putBoolean(VoiceOptions.WIFI, it).apply()
            }
            hexDownload = ui.button(root, R.string.voice_hex_download) {
                HexModelStore.download(this, prefs.getBoolean(VoiceOptions.WIFI, true)); refresh()
            }
            hexCancel = ui.button(root, R.string.voice_hex_cancel) { HexModelStore.cancel(this); refresh() }
        } else if (options.moonshine) {
            ui.label(root, R.string.voice_settings_moonshine_hint)
            moonshineStatus = ui.label(root)
            moonshineWifi = ui.toggle(root, R.string.voice_wifi_only, prefs.getBoolean(VoiceOptions.WIFI, true)) {
                prefs.edit().putBoolean(VoiceOptions.WIFI, it).apply()
            }
            moonshineDownload = ui.button(root, R.string.voice_moonshine_download) {
                MoonshineModelStore.download(this, prefs.getBoolean(VoiceOptions.WIFI, true)); refresh()
            }
            moonshineCancel = ui.button(root, R.string.voice_moonshine_cancel) { MoonshineModelStore.cancel(this); refresh() }
        } else ui.label(root, R.string.voice_settings_google_hint)

        ui.heading(root, R.string.voice_settings_formatting)
        if (options.localModel) {
            ui.toggle(root, R.string.voice_settings_extra_formatting, !options.modelOutputOnly) {
                prefs.edit().putBoolean(VoiceOptions.rawKey(options.engine), !it).apply(); render()
            }
            ui.label(root, if (options.modelOutputOnly) { if (options.hex) R.string.voice_hex_original_hint else R.string.voice_settings_original_hint } else R.string.voice_settings_extra_hint)
        }
        val formatting = ui.column(root)
        ui.visible(formatting, !options.modelOutputOnly)
        ui.label(formatting, R.string.voice_settings_punctuation)
        val punctuationChoices = buildList {
            add(PunctuationText.OFF to R.string.voice_settings_keep_punctuation)
            if (!options.localModel && Build.VERSION.SDK_INT >= 33) add(PunctuationText.ANDROID to R.string.voice_settings_google_punctuation)
            if (PunctuationBackend.bundled) add(PunctuationText.SMALL to R.string.voice_settings_small_punctuation)
        }
        ui.choices(formatting, punctuationChoices, options.punctuation) {
            prefs.edit().putString(VoiceOptions.punctuationKey(options.engine), it).apply(); render()
        }
        ui.label(formatting, when (options.punctuation) {
            PunctuationText.ANDROID -> R.string.voice_settings_google_punctuation_hint
            PunctuationText.SMALL -> R.string.voice_settings_small_punctuation_hint
            else -> R.string.voice_settings_keep_punctuation_hint
        })
        ui.toggle(formatting, R.string.voice_settings_capitalization, options.fastFormatting) {
            prefs.edit().putBoolean(VoiceOptions.fastKey(options.engine), it).apply(); render()
        }
        ui.label(formatting, R.string.voice_settings_capitalization_hint)
        if (options.fastFormatting) ui.button(formatting, R.string.voice_protected_capitals) {
            startActivity(Intent(this, VoiceCapitalizationActivity::class.java))
        }
        ui.button(formatting, R.string.voice_settings_cleanup) { showCleanup() }
        cleanupSummary = ui.label(formatting)

        // Downloads remain manageable even if the user switches engines or disables formatting.
        moonshineBackground = ui.column(root)
        moonshineBackgroundStatus = ui.label(moonshineBackground)
        ui.button(moonshineBackground, R.string.voice_moonshine_cancel) { MoonshineModelStore.cancel(this); refresh() }
        hexBackground = ui.column(root)
        hexBackgroundStatus = ui.label(hexBackground)
        ui.button(hexBackground, R.string.voice_hex_cancel) { HexModelStore.cancel(this); refresh() }
        downloadStatus = ui.label(root)
        manageDownload = ui.button(root, R.string.voice_settings_manage_download) { showCleanup() }
        val advanced = ui.column()
        ui.button(root, R.string.voice_settings_advanced) {
            advancedExpanded = !advancedExpanded; ui.visible(advanced, advancedExpanded)
        }
        root.addView(advanced)
        ui.visible(advanced, advancedExpanded)
        if (!options.localModel) {
            ui.toggle(advanced, R.string.voice_continuous_audio, Build.VERSION.SDK_INT >= 33 && prefs.getBoolean("continuous_audio", true)) {
                prefs.edit().putBoolean("continuous_audio", it).apply()
            }.isEnabled = Build.VERSION.SDK_INT >= 33
            ui.label(advanced, R.string.voice_continuous_hint)
        }
        ui.label(advanced, R.string.voice_shortcuts_hint)
        ui.button(advanced, R.string.chord_settings_title) {
            startActivity(Intent(this, com.kinetica.keyboard.settings.ChordSettingsActivity::class.java))
        }
        ui.button(advanced, R.string.edge_swipe_settings_title) {
            startActivity(Intent(this, com.kinetica.keyboard.settings.EdgeSwipeSettingsActivity::class.java))
        }
        ui.button(advanced, R.string.voice_diagnostics) { startActivity(Intent(this, VoiceDiagnosticsActivity::class.java)) }
        ui.button(advanced, R.string.voice_app_settings) {
            startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$packageName")))
        }
        ui.button(root, R.string.voice_done) { finish() }
        scroll = ScrollView(this).apply { addView(root); post { scrollTo(0, offset) } }
        setContentView(scroll)
        refresh()
    }

    private fun refresh() {
        ui.visible(permissionBox, checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
        // Process completed downloads even when their engine's controls are hidden.
        val hexProgress = HexModelStore.progress(this)
        val hexBusy = HexModelStore.busy(this)
        val hexReady = HexModelStore.ready(this)
        hexStatus?.text = if (HexBackend.available) hexProgress else getString(R.string.voice_hex_not_built)
        hexDownload?.let { ui.visible(it, !hexReady && !hexBusy); it.isEnabled = HexBackend.available }
        hexCancel?.let { ui.visible(it, hexBusy) }
        hexWifi?.let { ui.visible(it, !hexReady); it.isEnabled = !hexBusy && !VoiceModelStore.busy(this) && !MoonshineModelStore.busy(this) }
        val moonProgress = MoonshineModelStore.progress(this)
        val moonBusy = MoonshineModelStore.busy(this)
        val moonReady = MoonshineModelStore.ready(this)
        moonshineStatus?.text = if (MoonshineBackend.available) moonProgress else getString(R.string.voice_moonshine_not_built)
        moonshineDownload?.let { ui.visible(it, !moonReady && !moonBusy); it.isEnabled = MoonshineBackend.available }
        moonshineCancel?.let { ui.visible(it, moonBusy) }
        moonshineWifi?.let { ui.visible(it, !moonReady); it.isEnabled = !hexBusy && !moonBusy && !VoiceModelStore.busy(this) }
        val progress = VoiceModelStore.progress(this)
        val busy = VoiceModelStore.busy(this)
        val options = VoicePreferences.read(prefs)
        moonshineBackgroundStatus.text = getString(R.string.voice_settings_moonshine_background, moonProgress)
        ui.visible(moonshineBackground, !options.moonshine && moonBusy)
        hexBackgroundStatus.text = getString(R.string.voice_hex_background, hexProgress)
        ui.visible(hexBackground, !options.hex && hexBusy)
        cleanupSummary.setText(when {
            !LocalCleanup.available -> R.string.voice_llm_not_built
            !options.automaticCleanup -> R.string.voice_settings_cleanup_off
            !VoiceModelStore.active(this).isFile -> R.string.voice_settings_cleanup_needs_model
            else -> R.string.voice_settings_cleanup_on
        })
        downloadStatus.text = progress.orEmpty()
        ui.visible(downloadStatus, busy)
        ui.visible(manageDownload, busy)
    }
    override fun onResume() { super.onResume(); refresh(); handler.post(poll) }
    override fun onPause() { handler.removeCallbacks(poll); super.onPause() }
    override fun onSaveInstanceState(outState: Bundle) { outState.putBoolean("advanced", advancedExpanded); super.onSaveInstanceState(outState) }
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults); refresh()
    }
}
