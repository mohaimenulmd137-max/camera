package com.example.media

import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns

/**
 * Helper for launching the phone's standalone Voice Recorder app (so switching back to CineToon
 * doesn't cancel a modal RECORD_SOUND_ACTION sub-activity) and reading media metadata.
 */
object ExternalAudioHelper {

    private val knownRecorderPackages = listOf(
        "com.miui.soundrecorder",
        "com.sec.android.app.voicenote",
        "com.google.android.apps.recorder",
        "com.oplus.soundrecorder",
        "com.coloros.soundrecorder",
        "com.android.soundrecorder"
    )

    fun launchDefaultVoiceRecorder(context: Context): Boolean {
        val pm = context.packageManager

        // 1) Try launching a known standalone Voice Recorder app in its own separate task
        for (pkg in knownRecorderPackages) {
            val launchIntent = pm.getLaunchIntentForPackage(pkg)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                context.startActivity(launchIntent)
                return true
            }
        }

        // 2) Resolve whatever handles RECORD_SOUND_ACTION and launch its main app launcher if available
        val probeIntent = Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION)
        val resolvedPkg = probeIntent.resolveActivity(pm)?.packageName
        if (resolvedPkg != null) {
            val mainLaunch = pm.getLaunchIntentForPackage(resolvedPkg)
            if (mainLaunch != null) {
                mainLaunch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                context.startActivity(mainLaunch)
                return true
            }
            probeIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(probeIntent)
            return true
        }

        return false
    }

    fun getDisplayName(context: Context, uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx) ?: "Media"
            }
        }
        return uri.lastPathSegment ?: "Selected Media"
    }

    fun getDurationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            runCatching { retriever.release() }
        }
    }
}
