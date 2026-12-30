package com.carlos.jellyfinclient.cast

import android.content.Context
import android.net.Uri
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.images.WebImage

/**
 * Safe wrapper around Google Cast SDK so devices without Google Play Services
 * (such as Fire TV Stick) never crash.
 */
object GoogleCastHelper {
    fun isAvailable(context: Context): Boolean = runCatching {
        GoogleApiAvailability.getInstance()
            .isGooglePlayServicesAvailable(context) == ConnectionResult.SUCCESS
    }.getOrDefault(false)

    fun hasActiveSession(context: Context): Boolean {
        if (!isAvailable(context)) return false
        return runCatching {
            CastContext.getSharedInstance(context).sessionManager.currentCastSession != null
        }.getOrDefault(false)
    }

    fun connectedDeviceName(context: Context): String? {
        if (!isAvailable(context)) return null
        return runCatching {
            CastContext.getSharedInstance(context).sessionManager.currentCastSession?.castDevice?.friendlyName
        }.getOrNull()
    }

    fun loadMedia(
        context: Context,
        title: String,
        subtitle: String,
        imageUrl: String?,
        streamUrl: String,
        contentType: String = "video/mp4",
        startPositionMs: Long = 0L,
    ): Result<String> = runCatching {
        check(isAvailable(context)) { "Google Cast no disponible en este dispositivo" }
        val session = CastContext.getSharedInstance(context).sessionManager.currentCastSession
            ?: error("Conecta primero a un Chromecast desde el botón Cast")
        val remoteClient = session.remoteMediaClient
            ?: error("El Chromecast no está listo todavía")

        val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
            putString(MediaMetadata.KEY_TITLE, title)
            if (subtitle.isNotBlank()) putString(MediaMetadata.KEY_SUBTITLE, subtitle)
            if (!imageUrl.isNullOrBlank()) addImage(WebImage(Uri.parse(imageUrl)))
        }
        val mediaInfo = MediaInfo.Builder(streamUrl)
            .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
            .setContentType(contentType)
            .setMetadata(metadata)
            .build()
        val request = MediaLoadRequestData.Builder()
            .setMediaInfo(mediaInfo)
            .setAutoplay(true)
            .setCurrentTime(startPositionMs.coerceAtLeast(0L))
            .build()
        remoteClient.load(request)
        session.castDevice?.friendlyName ?: "Chromecast"
    }
}
