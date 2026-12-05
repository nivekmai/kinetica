package com.kinetica.keyboard.voice

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.os.ParcelFileDescriptor
import com.kinetica.keyboard.R
import java.io.File
import java.util.concurrent.Executors

/** DownloadManager survives activity/process restarts; only a completely verified directory is usable. */
object MoonshineModelStore {
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var verifying = false
    @Volatile private var generation = 0L
    @Volatile private var message = 0
    private fun prefs(c: Context) = c.getSharedPreferences("moonshine_download", Context.MODE_PRIVATE)
    private fun manager(c: Context) = c.getSystemService(DownloadManager::class.java)
    fun directory(c: Context) = File(c.noBackupFilesDir, "moonshine-medium-${MoonshineModel.REVISION}")
    fun ready(c: Context): Boolean = File(directory(c), "verified").isFile &&
        MoonshineModel.assets.all { File(directory(c), it.name).length() == it.bytes }
    private fun ids(c: Context) = MoonshineModel.assets.map { prefs(c).getLong(it.name, -1) }
    fun busy(c: Context) = verifying || ids(c).any { it != -1L }

    fun download(c: Context, wifiOnly: Boolean) {
        if (busy(c) || ready(c)) return
        val enqueued = mutableListOf<Long>()
        try {
            val editor = prefs(c).edit()
            for (asset in MoonshineModel.assets) {
                val name = "moonshine-${asset.name}.part"
                File(c.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), name).delete()
                val request = DownloadManager.Request(Uri.parse(MoonshineModel.BASE_URL + asset.name))
                    .setTitle("Moonshine Medium: ${asset.name}")
                    .setDestinationInExternalFilesDir(c, Environment.DIRECTORY_DOWNLOADS, name)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE)
                    .setAllowedOverMetered(!wifiOnly).setAllowedOverRoaming(false)
                if (wifiOnly) request.setAllowedNetworkTypes(DownloadManager.Request.NETWORK_WIFI)
                val id = manager(c).enqueue(request)
                enqueued.add(id)
                editor.putLong(asset.name, id)
            }
            editor.apply()
            message = 0
        } catch (_: Exception) {
            enqueued.forEach { runCatching { manager(c).remove(it) } }
            prefs(c).edit().clear().apply()
            message = R.string.voice_download_failed
        }
    }

    fun progress(c: Context): String {
        if (verifying) return c.getString(R.string.voice_verifying)
        if (ready(c)) return c.getString(R.string.voice_moonshine_ready)
        val ids = ids(c)
        if (ids.all { it == -1L }) return c.getString(if (message != 0) message else R.string.voice_moonshine_needed)
        try {
            var complete = true
            var bytes = 0L
            for (id in ids) {
                manager(c).query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                    check(cursor.moveToFirst())
                    val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    check(status != DownloadManager.STATUS_FAILED)
                    complete = complete && status == DownloadManager.STATUS_SUCCESSFUL
                    bytes += cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)).coerceAtLeast(0)
                }
            }
            if (complete) {
                install(c.applicationContext, ids)
                return c.getString(R.string.voice_verifying)
            }
            return c.getString(R.string.voice_download_progress, bytes / 1000000, MoonshineModel.bytes / 1000000)
        } catch (_: Exception) {
            cancel(c)
            message = R.string.voice_download_failed
            return c.getString(message)
        }
    }

    private fun install(c: Context, downloads: List<Long>) {
        verifying = true
        val ticket = generation
        worker.execute {
            val dir = directory(c)
            try {
                dir.mkdirs()
                File(dir, "verified").delete()
                MoonshineModel.assets.zip(downloads).forEach { (asset, id) ->
                    val part = File(dir, asset.name + ".part")
                    try {
                        ParcelFileDescriptor.AutoCloseInputStream(manager(c).openDownloadedFile(id)).use { input ->
                            part.outputStream().use { MoonshineModel.copyVerified(input, it, asset) { ticket != generation } }
                        }
                        synchronized(this) {
                            check(ticket == generation)
                            check(part.renameTo(File(dir, asset.name)))
                        }
                    } finally { part.delete() }
                }
                synchronized(this) {
                    check(ticket == generation)
                    File(dir, "verified").writeText(MoonshineModel.REVISION)
                    message = 0
                }
            } catch (_: Exception) {
                if (ticket == generation) message = R.string.voice_download_failed
            } finally {
                downloads.forEach { runCatching { manager(c).remove(it) } }
                if (ids(c) == downloads) prefs(c).edit().clear().apply()
                verifying = false
            }
        }
    }

    @Synchronized fun cancel(c: Context) {
        generation++
        ids(c).filter { it != -1L }.forEach { runCatching { manager(c).remove(it) } }
        prefs(c).edit().clear().apply()
        message = R.string.voice_download_cancelled
    }
}
