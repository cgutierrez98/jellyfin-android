package com.carlos.jellyfinclient.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.util.Rational
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import androidx.media3.ui.SubtitleView
import com.carlos.jellyfinclient.JellyfinApp
import com.carlos.jellyfinclient.PipState
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.MediaSegmentDto
import com.carlos.jellyfinclient.data.api.MediaStreamDto
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.data.api.buildMediaBrowserAuthHeader
import com.carlos.jellyfinclient.data.local.JellyfinSession
import com.carlos.jellyfinclient.data.repository.JellyfinRepository
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal fun Context.findActivity(): Activity? {
    var ctx: Context? = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

private data class TrackOption(
    val label: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val selected: Boolean,
    val language: String = "",
)

@androidx.annotation.OptIn(UnstableApi::class)
private val resizeModes = listOf(
    AspectRatioFrameLayout.RESIZE_MODE_FIT to "Ajustar",
    AspectRatioFrameLayout.RESIZE_MODE_ZOOM to "Zoom",
    AspectRatioFrameLayout.RESIZE_MODE_FILL to "Estirar",
)

private val hlsBitrateOptions = listOf(
    2_000_000 to "2 Mbps",
    4_000_000 to "4 Mbps",
    8_000_000 to "8 Mbps",
    20_000_000 to "20 Mbps",
)

private val playbackSpeeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    repository: JellyfinRepository,
    session: JellyfinSession,
    itemId: String,
    startPositionMs: Long,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isInPipMode by PipState.isInPipMode.collectAsState()
    val offlineDownloads = remember { (context.applicationContext as JellyfinApp).container.offlineDownloads }
    var isPlayingOffline by remember { mutableStateOf(false) }

    var activeItemId by remember(itemId) { mutableStateOf(itemId) }
    var activeStartMs by remember(itemId) { mutableLongStateOf(startPositionMs) }
    var previousEpisode by remember { mutableStateOf<BaseItemDto?>(null) }
    var nextEpisode by remember { mutableStateOf<BaseItemDto?>(null) }
    var seasonEpisodesList by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var activeSeriesId by remember { mutableStateOf<String?>(null) }
    var seasonsList by remember { mutableStateOf<List<BaseItemDto>>(emptyList()) }
    var selectedSeasonId by remember { mutableStateOf<String?>(null) }
    var showEpisodesDialog by remember { mutableStateOf(false) }
    var showNextOverlay by remember { mutableStateOf(false) }
    var nextCountdown by remember { mutableIntStateOf(5) }
    var sleepRemainingSec by remember { mutableLongStateOf(0L) }
    var sleepStopAtEnd by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }
    var sleepTriggeredHint by remember { mutableStateOf<String?>(null) }

    var title by remember { mutableStateOf("Cargando...") }
    var subtitle by remember { mutableStateOf("") }
    var mediaSourceId by remember { mutableStateOf<String?>(null) }
    var externalSubtitles by remember { mutableStateOf<List<MediaStreamDto>>(emptyList()) }
    var lastPreparedItemId by remember { mutableStateOf<String?>(null) }
    var useDirectPlay by remember { mutableStateOf(!session.preferHls) }
    var useSoftwareDecoder by remember { mutableStateOf(false) }
    var useMpv by remember { mutableStateOf(session.preferMpv) }
    var showSlowBufferHint by remember { mutableStateOf(false) }
    var hlsBitrateIndex by remember { mutableIntStateOf(2) }
    var speedIndex by remember { mutableIntStateOf(1) }
    var mediaSegments by remember { mutableStateOf<List<MediaSegmentDto>>(emptyList()) }
    var appliedPrefsForItemId by remember { mutableStateOf<String?>(null) }
    var gestureHudLabel by remember { mutableStateOf<String?>(null) }
    var gestureHudIsBrightness by remember { mutableStateOf(true) }
    var doubleTapSeekBadge by remember { mutableStateOf<String?>(null) }
    var fallbackTried by remember { mutableStateOf(false) }
    var showControls by remember { mutableStateOf(true) }
    var controlsLocked by remember { mutableStateOf(false) }
    var showRemaining by remember { mutableStateOf(true) }
    var resizeModeIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var positionMs by remember { mutableLongStateOf(startPositionMs) }
    var bufferedMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var currentTracks by remember { mutableStateOf(Tracks.EMPTY) }
    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubtitleDialog by remember { mutableStateOf(false) }

    val exoPlayer = remember(session.accessToken, session.deviceId, useSoftwareDecoder) {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(false)
            .setConnectTimeoutMs(20_000)
            .setReadTimeoutMs(30_000)
            .setDefaultRequestProperties(
                mapOf(
                    "Authorization" to buildMediaBrowserAuthHeader(
                        deviceId = session.deviceId,
                        token = session.accessToken,
                    ),
                    "X-Emby-Token" to session.accessToken,
                )
            )
        val dataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)
        val renderersFactory = DefaultRenderersFactory(context)
            .setEnableDecoderFallback(true)
            .apply {
                if (useSoftwareDecoder) {
                    setMediaCodecSelector { mimeType, requiresSecureDecoder, requiresTunnelingDecoder ->
                        val all = MediaCodecSelector.DEFAULT.getDecoderInfos(
                            mimeType,
                            requiresSecureDecoder,
                            requiresTunnelingDecoder,
                        )
                        if (mimeType.startsWith("video/")) {
                            val sw = all.filter {
                                it.softwareOnly ||
                                    it.name.startsWith("c2.android.", ignoreCase = true) ||
                                    it.name.startsWith("OMX.google.", ignoreCase = true)
                            }
                            if (sw.isNotEmpty()) sw + all.filterNot { it in sw } else all
                        } else {
                            all
                        }
                    }
                }
            }
        val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
        val isMetered = cm?.isActiveNetworkMetered == true
        val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                if (isMetered) 10_000 else 15_000,
                if (isMetered) 20_000 else 60_000,
                2_500,
                5_000,
            )
            .build()
        ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, /* handleAudioFocus= */ true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                playWhenReady = true
            }
    }

    // Release each ExoPlayer instance cleanly when recreated (HW <-> SW) or leaving screen,
    // and expose a MediaSession for lock screen / Bluetooth headset / watch controls.
    DisposableEffect(exoPlayer) {
        val mediaSession = runCatching {
            MediaSession.Builder(context, exoPlayer)
                .setId("jellyfin_player_${System.nanoTime()}")
                .build()
        }.getOrNull()
        onDispose {
            runCatching { mediaSession?.release() }
            exoPlayer.release()
        }
    }

    // Show a quick SW-decoder hint if initial buffering stalls for > 6 seconds on HW decoder
    LaunchedEffect(isBuffering, errorMessage, useSoftwareDecoder) {
        if (isBuffering && errorMessage == null && !useSoftwareDecoder) {
            showSlowBufferHint = false
            delay(6_000)
            showSlowBufferHint = true
        } else {
            showSlowBufferHint = false
        }
    }

    // Lock landscape + immersive fullscreen + keep screen awake while in PlayerScreen
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val previousOrientation = activity?.requestedOrientation ?: ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        val window = activity?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val insetsController = window?.let { WindowCompat.getInsetsController(it, it.decorView) }
        insetsController?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController?.hide(WindowInsetsCompat.Type.systemBars())

        onDispose {
            val stopPos = positionMs.coerceAtLeast(0L)
            val totalDur = durationMs.coerceAtLeast(0L)
            if (isPlayingOffline) {
                offlineDownloads.updatePlaybackProgress(activeItemId, stopPos, totalDur)
            } else {
                scope.launch {
                    repository.reportPlaybackStopped(activeItemId, mediaSourceId, stopPos)
                }
            }
            window?.let {
                it.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                val lp = it.attributes
                lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                it.attributes = lp
            }
            activity?.requestedOrientation = previousOrientation
            insetsController?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    // Restore remembered player brightness when opening a video
    LaunchedEffect(session.playerBrightness) {
        val remembered = session.playerBrightness
        if (remembered in 0.05f..1f) {
            context.findActivity()?.window?.let { win ->
                val lp = win.attributes
                lp.screenBrightness = remembered
                win.attributes = lp
            }
        }
    }

    // Keep automatic PiP state + RemoteActions synced for mobile swipe-home / Home button.
    // Re-assert FLAG_KEEP_SCREEN_ON so buffering/pauses never drop the wake flag.
    DisposableEffect(isPlaying, isBuffering) {
        val activity = context.findActivity()
        val window = activity?.window
        val activePlayback = isPlaying || isBuffering
        PipState.isVideoActive = activePlayback
        PipState.isPlaying = isPlaying
        if (activity != null) {
            runCatching {
                activity.setPictureInPictureParams(
                    PipState.buildParams(activity, isPlaying = isPlaying, autoEnter = activePlayback)
                )
            }
        }
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            PipState.isVideoActive = false
            if (activity != null) {
                runCatching {
                    activity.setPictureInPictureParams(
                        PipState.buildParams(activity, isPlaying = false, autoEnter = false)
                    )
                }
            }
        }
    }

    // Handle PiP floating window RemoteAction buttons (-10s, Play/Pause, +10s)
    LaunchedEffect(exoPlayer) {
        PipState.commands.collect { command ->
            when (command) {
                PipState.CONTROL_REWIND ->
                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                PipState.CONTROL_FORWARD -> {
                    val target = exoPlayer.currentPosition + 10_000L
                    exoPlayer.seekTo(if (exoPlayer.duration > 0) target.coerceAtMost(exoPlayer.duration) else target)
                }
                PipState.CONTROL_TOGGLE ->
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
            }
        }
    }

    LaunchedEffect(doubleTapSeekBadge) {
        if (doubleTapSeekBadge != null) {
            delay(750)
            doubleTapSeekBadge = null
        }
    }

    // Listen to ExoPlayer events and fallback to HLS if Direct Play fails
    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                    errorMessage = null
                } else if (playbackState == Player.STATE_ENDED) {
                    isBuffering = false
                    if (isPlayingOffline && session.autoDeleteWatchedDownloads) {
                        offlineDownloads.deleteDownload(activeItemId)
                    }
                    if (session.smartDownloads && nextEpisode != null) {
                        val candidateNext = nextEpisode!!
                        scope.launch {
                            val detail = repository.getItemDetail(candidateNext.id).getOrDefault(candidateNext)
                            offlineDownloads.enqueueDownload(session, detail)
                        }
                    }
                    if (sleepStopAtEnd) {
                        sleepStopAtEnd = false
                        sleepTriggeredHint = "Temporizador finalizado al terminar el episodio"
                    } else if (nextEpisode != null) {
                        nextCountdown = 5
                        showNextOverlay = true
                        showControls = false
                    }
                } else if (playbackState == Player.STATE_IDLE) {
                    isBuffering = false
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onTracksChanged(tracks: Tracks) {
                currentTracks = tracks
                if (appliedPrefsForItemId != activeItemId && tracks.groups.isNotEmpty()) {
                    appliedPrefsForItemId = activeItemId
                    val builder = exoPlayer.trackSelectionParameters.buildUpon()
                    var changed = false
                    val audioPref = session.preferredAudioLang.lowercase()
                    if (audioPref.isNotBlank()) {
                        val match = extractTracks(tracks, C.TRACK_TYPE_AUDIO).firstOrNull {
                            it.language.equals(audioPref, ignoreCase = true) ||
                                it.label.contains(audioPref, ignoreCase = true)
                        }
                        if (match != null) {
                            val group = tracks.groups[match.groupIndex]
                            builder.setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, match.trackIndex))
                            changed = true
                        }
                    }
                    val subPref = session.preferredSubtitleLang.lowercase()
                    if (subPref == "off") {
                        builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                        changed = true
                    } else if (subPref.isNotBlank()) {
                        val match = extractTracks(tracks, C.TRACK_TYPE_TEXT).firstOrNull {
                            it.language.equals(subPref, ignoreCase = true) ||
                                it.label.contains(subPref, ignoreCase = true)
                        }
                        if (match != null) {
                            val group = tracks.groups[match.groupIndex]
                            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, match.trackIndex))
                            changed = true
                        }
                    }
                    if (changed) {
                        exoPlayer.trackSelectionParameters = builder.build()
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (useDirectPlay && !fallbackTried) {
                    fallbackTried = true
                    useDirectPlay = false
                    errorMessage = null
                } else {
                    errorMessage = error.localizedMessage ?: "Error de reproducción"
                    isBuffering = false
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose { exoPlayer.removeListener(listener) }
    }

    fun switchToEpisode(target: BaseItemDto) {
        val stopPos = if (useMpv) positionMs.coerceAtLeast(0L) else exoPlayer.currentPosition.coerceAtLeast(0L)
        val totalDur = if (useMpv) durationMs.coerceAtLeast(0L) else exoPlayer.duration.coerceAtLeast(0L)
        val prevId = activeItemId
        val prevSourceId = mediaSourceId
        showNextOverlay = false
        showEpisodesDialog = false
        showControls = true
        fallbackTried = false
        useDirectPlay = !session.preferHls
        mediaSourceId = null
        externalSubtitles = emptyList()
        mediaSegments = emptyList()
        previousEpisode = null
        nextEpisode = null
        activeStartMs = 0L
        positionMs = 0L
        durationMs = 0L
        if (isPlayingOffline) {
            offlineDownloads.updatePlaybackProgress(prevId, stopPos, totalDur)
        } else {
            scope.launch {
                repository.reportPlaybackStopped(prevId, prevSourceId, stopPos)
            }
        }
        activeItemId = target.id
    }

    fun playNextEpisode() {
        val target = nextEpisode ?: return
        switchToEpisode(target)
    }

    // Countdown to auto-advance when episode ends
    LaunchedEffect(showNextOverlay, nextEpisode?.id) {
        if (!showNextOverlay || nextEpisode == null) return@LaunchedEffect
        for (sec in 5 downTo 1) {
            nextCountdown = sec
            delay(1_000)
        }
        playNextEpisode()
    }

    // Load item metadata (with offline fallback) and discover next episode if playing a Series episode
    LaunchedEffect(activeItemId) {
        previousEpisode = null
        nextEpisode = null
        seasonEpisodesList = emptyList()
        val offlineEntry = offlineDownloads.getEntry(activeItemId)
        if (offlineEntry != null) {
            title = offlineEntry.title
            subtitle = offlineEntry.subtitle
        }
        repository.getItemDetail(activeItemId).onSuccess { detail ->
            if (!detail.seriesName.isNullOrBlank()) {
                title = detail.seriesName
                val epCode = if (detail.parentIndexNumber != null && detail.indexNumber != null) {
                    "T${detail.parentIndexNumber}:E${detail.indexNumber} • "
                } else ""
                subtitle = "$epCode${detail.name}"
            } else {
                title = detail.name
                subtitle = detail.productionYear?.toString().orEmpty()
            }
            val primarySource = detail.mediaSources.firstOrNull()
            mediaSourceId = primarySource?.id ?: detail.id
            val streams = primarySource?.mediaStreams.orEmpty()
            externalSubtitles = streams
                .filter { it.type.equals("Subtitle", ignoreCase = true) && it.isExternal }
            // Smart auto-switch to libmpv for tricky codecs/subtitles (Hi10P, DTS, TrueHD, ASS/SSA)
            if (!session.preferMpv && !useMpv) {
                val needsMpv = streams.any { st ->
                    val codec = st.codec?.lowercase().orEmpty()
                    val title = st.displayTitle?.lowercase().orEmpty()
                    when (st.type.lowercase()) {
                        "video" -> codec == "h264" && (title.contains("10-bit") || title.contains("10 bit") || title.contains("hi10"))
                        "audio" -> codec in setOf("dts", "dca", "truehd", "mlp")
                        "subtitle" -> codec in setOf("ass", "ssa")
                        else -> false
                    }
                }
                if (needsMpv) useMpv = true
            }
            mediaSegments = repository.getMediaSegments(activeItemId)

            val seriesId = detail.seriesId
            if (detail.type.equals("Episode", ignoreCase = true) && !seriesId.isNullOrBlank()) {
                activeSeriesId = seriesId
                selectedSeasonId = detail.seasonId
                val seasons = repository.getSeasons(seriesId).getOrDefault(emptyList())
                seasonsList = seasons
                val seasonEpisodes = repository.getEpisodes(seriesId, detail.seasonId).getOrDefault(emptyList())
                seasonEpisodesList = seasonEpisodes
                val currentIdx = seasonEpisodes.indexOfFirst { it.id == detail.id }
                previousEpisode = if (currentIdx > 0) seasonEpisodes[currentIdx - 1] else null
                val sameSeasonNext = if (currentIdx >= 0 && currentIdx + 1 < seasonEpisodes.size) {
                    seasonEpisodes[currentIdx + 1]
                } else null

                if (sameSeasonNext != null) {
                    nextEpisode = sameSeasonNext
                } else {
                    val seasonIdx = seasons.indexOfFirst { it.id == detail.seasonId }
                    if (seasonIdx >= 0 && seasonIdx + 1 < seasons.size) {
                        val nextSeasonEps = repository.getEpisodes(seriesId, seasons[seasonIdx + 1].id).getOrDefault(emptyList())
                        nextEpisode = nextSeasonEps.firstOrNull()
                    }
                }
            }
        }
    }

    // Prepare media source whenever item, mode or HLS bitrate changes
    val selectedBitrate = hlsBitrateOptions[hlsBitrateIndex].first
    LaunchedEffect(exoPlayer, activeItemId, mediaSourceId, useDirectPlay, selectedBitrate, useMpv) {
        if (useMpv) {
            exoPlayer.pause()
            exoPlayer.stop()
            return@LaunchedEffect
        }
        val localFile = offlineDownloads.getLocalFileIfExists(activeItemId)
        if (localFile != null) {
            isPlayingOffline = true
            val offlineEntry = offlineDownloads.getEntry(activeItemId)
            val resumeFrom = if (lastPreparedItemId == activeItemId && positionMs > 1_000L) {
                positionMs
            } else {
                activeStartMs
            }
            val offlineSubConfigs = offlineEntry?.subtitles
                ?.filter { java.io.File(it.filePath).exists() && java.io.File(it.filePath).length() > 0L }
                ?.map { sub ->
                    val mime = when (sub.format.lowercase()) {
                        "srt" -> MimeTypes.APPLICATION_SUBRIP
                        "ass", "ssa" -> MimeTypes.TEXT_SSA
                        else -> MimeTypes.TEXT_VTT
                    }
                    MediaItem.SubtitleConfiguration.Builder(Uri.fromFile(java.io.File(sub.filePath)))
                        .setMimeType(mime)
                        .setLanguage(sub.language.ifBlank { null })
                        .setLabel(sub.label.ifBlank { sub.language.uppercase() })
                        .build()
                }
                .orEmpty()

            val mediaItem = MediaItem.Builder()
                .setUri(Uri.fromFile(localFile))
                .apply {
                    if (offlineSubConfigs.isNotEmpty()) setSubtitleConfigurations(offlineSubConfigs)
                }
                .build()
            lastPreparedItemId = activeItemId
            isBuffering = true
            errorMessage = null
            exoPlayer.setMediaItem(mediaItem, resumeFrom)
            exoPlayer.prepare()
            exoPlayer.playWhenReady = true
            return@LaunchedEffect
        }
        isPlayingOffline = false

        val sourceId = mediaSourceId ?: return@LaunchedEffect
        val resumeFrom = if (lastPreparedItemId == activeItemId && positionMs > 1_000L) {
            positionMs
        } else {
            activeStartMs
        }
        val url = if (useDirectPlay) {
            UrlUtils.buildDirectPlayUrl(
                serverUrl = session.serverUrl,
                itemId = activeItemId,
                accessToken = session.accessToken,
                mediaSourceId = sourceId,
            )
        } else {
            UrlUtils.buildHlsTranscodeUrl(
                serverUrl = session.serverUrl,
                itemId = activeItemId,
                accessToken = session.accessToken,
                deviceId = session.deviceId,
                mediaSourceId = sourceId,
                maxBitrate = selectedBitrate,
            )
        }

        val subtitleConfigs = if (useDirectPlay) {
            externalSubtitles.map { stream ->
                val format = when (stream.codec?.lowercase()) {
                    "subrip", "srt" -> "srt" to MimeTypes.APPLICATION_SUBRIP
                    "ass", "ssa" -> "ass" to MimeTypes.TEXT_SSA
                    else -> "vtt" to MimeTypes.TEXT_VTT
                }
                val subUrl = UrlUtils.buildSubtitleUrl(
                    serverUrl = session.serverUrl,
                    itemId = activeItemId,
                    mediaSourceId = sourceId,
                    streamIndex = stream.index,
                    accessToken = session.accessToken,
                    format = format.first,
                )
                MediaItem.SubtitleConfiguration.Builder(Uri.parse(subUrl))
                    .setMimeType(format.second)
                    .setLanguage(stream.language)
                    .setLabel(stream.displayTitle ?: stream.title ?: stream.language?.uppercase() ?: "Sub ${stream.index}")
                    .build()
            }
        } else {
            emptyList()
        }

        val mediaItem = MediaItem.Builder()
            .setUri(url)
            .apply {
                if (!useDirectPlay) {
                    setMimeType(MimeTypes.APPLICATION_M3U8)
                } else if (subtitleConfigs.isNotEmpty()) {
                    setSubtitleConfigurations(subtitleConfigs)
                }
            }
            .build()

        lastPreparedItemId = activeItemId
        isBuffering = true
        errorMessage = null
        // Stop and clear previous item so switching Direct Play <-> HLS releases
        // any stalled/erroring hardware video decoder instance cleanly.
        exoPlayer.stop()
        exoPlayer.clearMediaItems()
        exoPlayer.setMediaItem(mediaItem, resumeFrom)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
        repository.reportPlaybackStart(activeItemId, sourceId, resumeFrom, useDirectPlay)
    }

    // Poll position and report progress to Jellyfin every ~10 seconds
    LaunchedEffect(exoPlayer, activeItemId) {
        var tick = 0
        while (true) {
            delay(500)
            if (!isScrubbing) {
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            }
            bufferedMs = exoPlayer.bufferedPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(0L)
            tick++
            if (tick % 20 == 0 && exoPlayer.playbackState == Player.STATE_READY) {
                val curPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                val curDur = exoPlayer.duration.coerceAtLeast(0L)
                if (isPlayingOffline) {
                    offlineDownloads.updatePlaybackProgress(activeItemId, curPos, curDur)
                } else {
                    repository.reportPlaybackProgress(
                        itemId = activeItemId,
                        mediaSourceId = mediaSourceId,
                        positionMs = curPos,
                        isPaused = !exoPlayer.isPlaying,
                        isDirectPlay = useDirectPlay,
                    )
                }
            }
        }
    }

    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    // Auto-hide controls after 4.5 seconds of inactivity while playing
    LaunchedEffect(showControls, isPlaying, isScrubbing, showAudioDialog, showSubtitleDialog, lastInteractionMs) {
        if (showControls && isPlaying && !isScrubbing && !showAudioDialog && !showSubtitleDialog) {
            delay(4_500)
            showControls = false
        }
    }

    val currentResize = resizeModes[resizeModeIndex]
    val playerFocusRequester = remember { FocusRequester() }
    val playPauseFocusRequester = remember { FocusRequester() }
    val errorButtonFocusRequester = remember { FocusRequester() }

    LaunchedEffect(showControls, controlsLocked, errorMessage) {
        delay(60)
        when {
            errorMessage != null -> runCatching { errorButtonFocusRequester.requestFocus() }
            showControls && !controlsLocked -> runCatching { playPauseFocusRequester.requestFocus() }
            else -> runCatching { playerFocusRequester.requestFocus() }
        }
    }

    if (useMpv) {
        val localFile = offlineDownloads.getLocalFileIfExists(activeItemId)
        val offlineEntry = offlineDownloads.getEntry(activeItemId)
        val isLocal = localFile != null
        val mpvUrl = localFile?.absolutePath ?: if (mediaSourceId != null) {
            UrlUtils.buildDirectPlayUrl(
                serverUrl = session.serverUrl,
                itemId = activeItemId,
                accessToken = session.accessToken,
                mediaSourceId = mediaSourceId,
            )
        } else {
            ""
        }
        val mpvSubs = if (isLocal) {
            offlineEntry?.subtitles
                ?.filter { java.io.File(it.filePath).exists() && java.io.File(it.filePath).length() > 0L }
                ?.map { it.filePath }
                .orEmpty()
        } else {
            val sourceId = mediaSourceId
            if (sourceId != null) {
                externalSubtitles.map { stream ->
                    val format = when (stream.codec?.lowercase()) {
                        "subrip", "srt" -> "srt"
                        "ass", "ssa" -> "ass"
                        else -> "vtt"
                    }
                    UrlUtils.buildSubtitleUrl(
                        serverUrl = session.serverUrl,
                        itemId = activeItemId,
                        mediaSourceId = sourceId,
                        streamIndex = stream.index,
                        accessToken = session.accessToken,
                        format = format,
                    )
                }
            } else emptyList()
        }
        MpvPlayerOverlay(
            url = mpvUrl,
            externalSubtitleUrls = mpvSubs,
            title = title,
            subtitle = subtitle,
            token = session.accessToken,
            startPositionMs = positionMs.coerceAtLeast(activeStartMs),
            subtitleScale = session.subtitleScale,
            subtitleBackground = session.subtitleBackground,
            normalizeAudio = session.normalizeAudio,
            autoSkipIntroCredits = session.autoSkipIntroCredits,
            mediaSegments = mediaSegments,
            previousEpisode = previousEpisode,
            nextEpisode = nextEpisode,
            seasonEpisodes = seasonEpisodesList,
            activeItemId = activeItemId,
            onSelectEpisode = { ep ->
                switchToEpisode(ep)
            },
            onPlaybackStarted = { startPos ->
                if (!isLocal) {
                    scope.launch {
                        repository.reportPlaybackStart(activeItemId, mediaSourceId, startPos, isDirectPlay = true)
                    }
                }
            },
            onProgressReport = { posMs, durMs, paused ->
                if (isLocal) {
                    offlineDownloads.updatePlaybackProgress(activeItemId, posMs, durMs)
                } else {
                    scope.launch {
                        repository.reportPlaybackProgress(activeItemId, mediaSourceId, posMs, paused, isDirectPlay = true)
                    }
                }
            },
            onPlaybackCompleted = {
                if (isLocal && session.autoDeleteWatchedDownloads) {
                    offlineDownloads.deleteDownload(activeItemId)
                }
                if (session.smartDownloads && nextEpisode != null) {
                    val candidateNext = nextEpisode!!
                    scope.launch {
                        val detail = repository.getItemDetail(candidateNext.id).getOrDefault(candidateNext)
                        offlineDownloads.enqueueDownload(session, detail)
                    }
                }
                if (!isLocal) {
                    scope.launch { repository.setPlayed(activeItemId, true) }
                }
            },
            onPositionChanged = { pos, dur ->
                positionMs = pos
                if (dur > 0L) durationMs = dur
            },
            onBrightnessChanged = { brightness ->
                scope.launch { repository.savePlayerBrightness(brightness) }
            },
            onSwitchToExo = { resumePos ->
                activeStartMs = resumePos
                positionMs = resumePos
                useMpv = false
            },
            onBack = { stopPos ->
                positionMs = stopPos
                onBack()
            },
        )
        return
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(playerFocusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                lastInteractionMs = System.currentTimeMillis()
                val overlayActive = showControls || errorMessage != null || showNextOverlay
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    KeyEvent.KEYCODE_SPACE -> {
                        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                        showControls = true
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                        showControls = true
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        val target = exoPlayer.currentPosition + 10_000L
                        exoPlayer.seekTo(if (durationMs > 0) target.coerceAtMost(durationMs) else target)
                        showControls = true
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER -> {
                        if (!overlayActive) {
                            showControls = true
                            true
                        } else {
                            // Let the focused button handle click
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!overlayActive) {
                            exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            true
                        } else {
                            // Let D-pad navigate between player buttons
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!overlayActive) {
                            val target = exoPlayer.currentPosition + 10_000L
                            exoPlayer.seekTo(if (durationMs > 0) target.coerceAtMost(durationMs) else target)
                            true
                        } else {
                            // Let D-pad navigate between player buttons
                            false
                        }
                    }
                    KeyEvent.KEYCODE_DPAD_UP,
                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                        if (!overlayActive) {
                            showControls = true
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                lastInteractionMs = System.currentTimeMillis()
                showControls = !showControls
            },
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    keepScreenOn = true
                    resizeMode = currentResize.first
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
                view.keepScreenOn = true
                view.resizeMode = currentResize.first
                view.subtitleView?.let { subView ->
                    subView.setFractionalTextSize(SubtitleView.DEFAULT_TEXT_SIZE_FRACTION * session.subtitleScale)
                    val bgColor = if (session.subtitleBackground) android.graphics.Color.argb(175, 0, 0, 0) else android.graphics.Color.TRANSPARENT
                    subView.setStyle(
                        CaptionStyleCompat(
                            android.graphics.Color.WHITE,
                            bgColor,
                            android.graphics.Color.TRANSPARENT,
                            if (session.subtitleBackground) CaptionStyleCompat.EDGE_TYPE_NONE else CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                            android.graphics.Color.BLACK,
                            null,
                        )
                    )
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        AnimatedVisibility(
            visible = doubleTapSeekBadge != null && !isInPipMode,
            enter = fadeIn(tween(120)) + scaleIn(tween(120), initialScale = 0.85f),
            exit = fadeOut(tween(200)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(JellyfinColors.Glass)
                    .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(50))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(
                    text = doubleTapSeekBadge.orEmpty(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }

        if (isBuffering && errorMessage == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.5f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = JellyfinColors.PrimaryLight,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        errorMessage?.let { msg ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(18.dp))
                    .background(JellyfinColors.Glass)
                    .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(18.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(msg, color = JellyfinColors.Error, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .focusRequester(errorButtonFocusRequester)
                            .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = { useDirectPlay = !useDirectPlay })
                            .clip(RoundedCornerShape(10.dp))
                            .background(JellyfinColors.Primary)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "Cambiar a ${if (useDirectPlay) "HLS" else "Direct Play"}",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = onBack)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "Volver",
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        )
                    }
                }
            }
        }

        // Animated controls overlay (hidden during error card or PiP window)
        AnimatedVisibility(
            visible = showControls && errorMessage == null && !isInPipMode,
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(260)),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (controlsLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                ) {
                    HoldToUnlockButton(
                        onUnlock = { controlsLocked = false },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0.0f to Color.Black.copy(alpha = 0.78f),
                                0.25f to Color.Black.copy(alpha = 0.22f),
                                0.70f to Color.Black.copy(alpha = 0.22f),
                                1.0f to Color.Black.copy(alpha = 0.88f),
                            )
                        ),
                ) {
                    // Top bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .tvFocusable(shape = CircleShape, onClick = onBack)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Volver",
                                tint = Color.White,
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (subtitle.isNotBlank()) {
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.OnSurfaceSecondary),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(
                                            if (useDirectPlay) JellyfinColors.Success.copy(alpha = 0.2f)
                                            else JellyfinColors.PrimarySoft
                                        )
                                        .border(
                                            1.dp,
                                            if (useDirectPlay) JellyfinColors.Success.copy(alpha = 0.45f)
                                            else JellyfinColors.Primary.copy(alpha = 0.5f),
                                            RoundedCornerShape(6.dp),
                                        )
                                        .padding(horizontal = 6.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = when {
                                            isPlayingOffline -> "OFFLINE"
                                            useDirectPlay -> "DIRECT PLAY"
                                            else -> "HLS"
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = if (isPlayingOffline || useDirectPlay) JellyfinColors.Success else JellyfinColors.PrimaryLight,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                        ),
                                    )
                                }
                            }
                        }

                        // Right top glass chips
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (!useDirectPlay) {
                                GlassPillButton(
                                    icon = null,
                                    label = hlsBitrateOptions[hlsBitrateIndex].second,
                                    onClick = { hlsBitrateIndex = (hlsBitrateIndex + 1) % hlsBitrateOptions.size },
                                )
                            }
                            GlassPillButton(
                                icon = null,
                                label = "${playbackSpeeds[speedIndex]}x",
                                onClick = {
                                    speedIndex = (speedIndex + 1) % playbackSpeeds.size
                                    exoPlayer.setPlaybackSpeed(playbackSpeeds[speedIndex])
                                },
                            )
                            GlassPillButton(
                                icon = null,
                                label = "MPV",
                                onClick = {
                                    exoPlayer.pause()
                                    exoPlayer.stop()
                                    useMpv = true
                                },
                            )
                            GlassPillButton(
                                icon = null,
                                label = if (useSoftwareDecoder) "SW" else "HW",
                                onClick = { useSoftwareDecoder = !useSoftwareDecoder },
                            )
                            GlassPillButton(
                                icon = null,
                                label = if (useDirectPlay) "HLS" else "Directo",
                                onClick = { useDirectPlay = !useDirectPlay },
                            )
                            GlassPillButton(
                                icon = Icons.Rounded.AspectRatio,
                                label = currentResize.second,
                                onClick = { resizeModeIndex = (resizeModeIndex + 1) % resizeModes.size },
                            )
                            GlassPillButton(
                                icon = Icons.Rounded.PictureInPictureAlt,
                                label = null,
                                onClick = {
                                    val act = context.findActivity()
                                    if (act != null) {
                                        runCatching {
                                            showControls = false
                                            act.enterPictureInPictureMode(
                                                PipState.buildParams(act, isPlaying = isPlaying, autoEnter = isPlaying)
                                            )
                                        }
                                    }
                                },
                            )
                            GlassPillButton(
                                icon = Icons.Rounded.Bedtime,
                                label = formatSleepBadge(sleepRemainingSec, sleepStopAtEnd),
                                accent = sleepRemainingSec > 0L || sleepStopAtEnd,
                                onClick = { showSleepDialog = true },
                            )
                            GlassPillButton(
                                icon = Icons.Rounded.LockOpen,
                                label = null,
                                onClick = { controlsLocked = true },
                            )
                        }
                    }

                    // Center controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalArrangement = Arrangement.spacedBy(42.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .tvFocusable(shape = CircleShape, onClick = {
                                    lastInteractionMs = System.currentTimeMillis()
                                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                })
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.38f))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Replay10,
                                contentDescription = "-10s",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(74.dp)
                                .focusRequester(playPauseFocusRequester)
                                .tvFocusable(shape = CircleShape, onClick = {
                                    lastInteractionMs = System.currentTimeMillis()
                                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                })
                                .shadow(18.dp, CircleShape)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedContent(
                                targetState = isPlaying,
                                transitionSpec = {
                                    (fadeIn(tween(150)) + scaleIn(tween(150), initialScale = 0.78f)) togetherWith
                                        (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.78f))
                                },
                                label = "playPauseMorph",
                            ) { playing ->
                                Icon(
                                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = "Play/Pause",
                                    tint = JellyfinColors.Background,
                                    modifier = Modifier.size(42.dp),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .tvFocusable(shape = CircleShape, onClick = {
                                    lastInteractionMs = System.currentTimeMillis()
                                    val target = exoPlayer.currentPosition + 10_000L
                                    exoPlayer.seekTo(if (durationMs > 0) target.coerceAtMost(durationMs) else target)
                                })
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.38f))
                                .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forward10,
                                contentDescription = "+10s",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                    }

                    // Bottom bar (custom sleek scrubber + Audio/Subtitles pills)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 24.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        val safeDuration = durationMs.coerceAtLeast(1L)
                        val displayFraction = if (isScrubbing) scrubFraction else (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                        val bufferedFraction = (bufferedMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
                        val displayPositionMs = (displayFraction * safeDuration).toLong()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = UrlUtils.formatDurationMs(displayPositionMs),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                            )
                            CinemaSeekBar(
                                progress = displayFraction,
                                buffered = bufferedFraction,
                                isScrubbing = isScrubbing,
                                onScrubStart = { fraction ->
                                    isScrubbing = true
                                    scrubFraction = fraction
                                },
                                onScrubChange = { fraction ->
                                    scrubFraction = fraction
                                },
                                onScrubEnd = { fraction ->
                                    val seekTo = (fraction * safeDuration).toLong()
                                    positionMs = seekTo
                                    exoPlayer.seekTo(seekTo)
                                    isScrubbing = false
                                },
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = if (showRemaining && durationMs > 0) {
                                    "-${UrlUtils.formatDurationMs((durationMs - displayPositionMs).coerceAtLeast(0L))}"
                                } else {
                                    UrlUtils.formatDurationMs(durationMs)
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = JellyfinColors.OnSurfaceSecondary,
                                    fontWeight = FontWeight.Medium,
                                ),
                                modifier = Modifier.clickable { showRemaining = !showRemaining },
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (previousEpisode != null) {
                                GlassPillButton(
                                    icon = Icons.Rounded.SkipPrevious,
                                    label = "Anterior",
                                    onClick = { previousEpisode?.let { switchToEpisode(it) } },
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            if (seasonEpisodesList.size > 1) {
                                GlassPillButton(
                                    icon = Icons.Rounded.VideoLibrary,
                                    label = "Episodios",
                                    onClick = { showEpisodesDialog = true },
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            if (nextEpisode != null) {
                                GlassPillButton(
                                    icon = Icons.Rounded.SkipNext,
                                    label = "Siguiente",
                                    onClick = { playNextEpisode() },
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            GlassPillButton(
                                icon = Icons.Rounded.Audiotrack,
                                label = "Audio",
                                onClick = { showAudioDialog = true },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            GlassPillButton(
                                icon = Icons.Rounded.Subtitles,
                                label = "Subtítulos",
                                onClick = { showSubtitleDialog = true },
                            )
                        }
                    }
                }
            }
        }
        // Skip Intro / Skip Credits button from MediaSegments API
        val activeSegment = remember(positionMs, mediaSegments) {
            val posTicks = UrlUtils.msToTicks(positionMs)
            mediaSegments.firstOrNull { seg ->
                val t = seg.type.lowercase()
                (t.contains("intro") || t.contains("outro") || t.contains("recap") || t.contains("credits")) &&
                    posTicks in seg.startTicks..seg.endTicks &&
                    seg.endTicks > seg.startTicks
            }
        }
        var lastAutoSkippedKey by remember(activeItemId) { mutableStateOf<String?>(null) }
        LaunchedEffect(activeSegment?.startTicks, activeSegment?.endTicks, session.autoSkipIntroCredits, showNextOverlay) {
            val seg = activeSegment ?: return@LaunchedEffect
            if (!session.autoSkipIntroCredits || showNextOverlay) return@LaunchedEffect
            val key = "${seg.type}:${seg.startTicks}:${seg.endTicks}"
            if (lastAutoSkippedKey != key) {
                lastAutoSkippedKey = key
                exoPlayer.seekTo(UrlUtils.ticksToMs(seg.endTicks))
            }
        }
        AnimatedVisibility(
            visible = activeSegment != null && !showNextOverlay && !isInPipMode,
            enter = fadeIn(tween(200)),
            exit = fadeOut(tween(180)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = if (showControls) 96.dp else 32.dp),
        ) {
            val seg = activeSegment ?: return@AnimatedVisibility
            val segLabel = when {
                seg.type.contains("recap", ignoreCase = true) -> "Saltar resumen"
                seg.type.contains("outro", ignoreCase = true) -> "Saltar créditos"
                else -> "Saltar intro"
            }
            Box(
                modifier = Modifier
                    .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                        exoPlayer.seekTo(UrlUtils.ticksToMs(seg.endTicks))
                    })
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Text(
                    text = segLabel,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
        }

        // Brightness / Volume gesture HUD
        AnimatedVisibility(
            visible = gestureHudLabel != null,
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(200)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 68.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(JellyfinColors.Glass)
                    .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (gestureHudIsBrightness) Icons.Rounded.BrightnessMedium else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = gestureHudLabel.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(color = Color.White, fontWeight = FontWeight.SemiBold),
                )
            }
        }

        // Unified touch gesture zones when controls are hidden:
        // Left: vertical swipe = brightness, double-tap = -10s, tap = show controls
        // Center: tap = show controls
        // Right: vertical swipe = volume, double-tap = +10s, tap = show controls
        if (!controlsLocked && !showControls && !isInPipMode && errorMessage == null) {
            val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
            val maxVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    lastInteractionMs = System.currentTimeMillis()
                                    showControls = true
                                },
                                onDoubleTap = {
                                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                    doubleTapSeekBadge = "-10 s"
                                },
                            )
                        }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    gestureHudLabel = null
                                    val saved = context.findActivity()?.window?.attributes?.screenBrightness ?: -1f
                                    if (saved in 0.05f..1f) {
                                        scope.launch { repository.savePlayerBrightness(saved) }
                                    }
                                },
                                onDragCancel = { gestureHudLabel = null },
                                onVerticalDrag = { _, dragAmount ->
                                    val win = context.findActivity()?.window ?: return@detectVerticalDragGestures
                                    val current = if (win.attributes.screenBrightness < 0f) 0.5f else win.attributes.screenBrightness
                                    val next = (current - dragAmount / 700f).coerceIn(0.05f, 1f)
                                    val lp = win.attributes
                                    lp.screenBrightness = next
                                    win.attributes = lp
                                    gestureHudIsBrightness = true
                                    gestureHudLabel = "${(next * 100).roundToInt()}%"
                                },
                            )
                        },
                )
                Box(
                    modifier = Modifier
                        .weight(0.3f)
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    lastInteractionMs = System.currentTimeMillis()
                                    showControls = true
                                },
                            )
                        },
                )
                Box(
                    modifier = Modifier
                        .weight(0.35f)
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onTap = {
                                    lastInteractionMs = System.currentTimeMillis()
                                    showControls = true
                                },
                                onDoubleTap = {
                                    val target = exoPlayer.currentPosition + 10_000L
                                    exoPlayer.seekTo(if (durationMs > 0) target.coerceAtMost(durationMs) else target)
                                    doubleTapSeekBadge = "+10 s"
                                },
                            )
                        }
                        .pointerInput(Unit) {
                            var accum = 0f
                            detectVerticalDragGestures(
                                onDragStart = { accum = 0f },
                                onDragEnd = { gestureHudLabel = null },
                                onDragCancel = { gestureHudLabel = null },
                                onVerticalDrag = { _, dragAmount ->
                                    accum -= dragAmount
                                    if (kotlin.math.abs(accum) > 45f) {
                                        val delta = if (accum > 0) 1 else -1
                                        accum = 0f
                                        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        val next = (cur + delta).coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                        gestureHudIsBrightness = false
                                        gestureHudLabel = "${(next * 100 / maxVol)}%"
                                    }
                                },
                            )
                        },
                )
            }
        }

        // Keep the SW-decoder hint above the gesture overlay so taps are never swallowed,
        // and hide it while full controls are visible so it never overlaps the Play/Pause button.
        if (isBuffering && errorMessage == null && showSlowBufferHint && !showControls && !isInPipMode) {
            Row(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 116.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .tvFocusable(shape = RoundedCornerShape(50), onClick = { useSoftwareDecoder = true })
                        .clip(RoundedCornerShape(50))
                        .background(JellyfinColors.Glass)
                        .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Probar SW",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
                Box(
                    modifier = Modifier
                        .tvFocusable(
                            shape = RoundedCornerShape(50),
                            onClick = {
                                exoPlayer.pause()
                                exoPlayer.stop()
                                useMpv = true
                            },
                        )
                        .clip(RoundedCornerShape(50))
                        .background(JellyfinColors.PrimarySoft)
                        .border(1.dp, JellyfinColors.Primary.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(
                        text = "Abrir con MPV",
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }

        // Netflix-style auto-next episode overlay card
        AnimatedVisibility(
            visible = showNextOverlay && nextEpisode != null && !isInPipMode,
            enter = fadeIn(tween(240)) + slideInVertically(tween(260)) { it / 3 },
            exit = fadeOut(tween(180)) + slideOutVertically(tween(200)) { it / 3 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 28.dp, bottom = 28.dp),
        ) {
            val next = nextEpisode ?: return@AnimatedVisibility
            val nextLabel = if (next.parentIndexNumber != null && next.indexNumber != null) {
                "T${next.parentIndexNumber}:E${next.indexNumber} • ${next.name}"
            } else {
                next.name
            }
            Column(
                modifier = Modifier
                    .width(290.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(JellyfinColors.Glass)
                    .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Siguiente episodio en ${nextCountdown}s",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = JellyfinColors.PrimaryLight,
                        fontWeight = FontWeight.Bold,
                    ),
                )
                Text(
                    text = nextLabel,
                    style = MaterialTheme.typography.titleMedium.copy(color = Color.White),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(38.dp)
                            .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = { playNextEpisode() })
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Reproducir ya",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color.Black,
                                fontWeight = FontWeight.Bold,
                            ),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .height(38.dp)
                            .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = { showNextOverlay = false })
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.14f))
                            .padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Cancelar",
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                }
            }
        }
    }

    if (showEpisodesDialog && seasonEpisodesList.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showEpisodesDialog = false },
            containerColor = JellyfinColors.Surface,
            shape = RoundedCornerShape(20.dp),
            title = {
                Text(
                    text = "Episodios",
                    style = MaterialTheme.typography.titleLarge.copy(color = JellyfinColors.OnBackground),
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (seasonsList.size > 1 && !activeSeriesId.isNullOrBlank()) {
                        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(seasonsList, key = { it.id }) { s ->
                                val isSelected = s.id == selectedSeasonId
                                Box(
                                    modifier = Modifier
                                        .tvFocusable(shape = RoundedCornerShape(50), onClick = {
                                            selectedSeasonId = s.id
                                            val sid = activeSeriesId ?: return@tvFocusable
                                            scope.launch {
                                                seasonEpisodesList = repository.getEpisodes(sid, s.id).getOrDefault(emptyList())
                                            }
                                        })
                                        .clip(RoundedCornerShape(50))
                                        .background(if (isSelected) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                                        .border(
                                            1.dp,
                                            if (isSelected) JellyfinColors.PrimaryLight else JellyfinColors.Border,
                                            RoundedCornerShape(50),
                                        )
                                        .padding(horizontal = 12.dp, vertical = 6.dp),
                                ) {
                                    Text(
                                        text = s.indexNumber?.let { "T$it" } ?: s.name.take(10),
                                        color = if (isSelected) JellyfinColors.PrimaryLight else Color.White,
                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    )
                                }
                            }
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.height(260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(seasonEpisodesList, key = { it.id }) { ep ->
                            val isCurrent = ep.id == activeItemId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                                        if (!isCurrent) switchToEpisode(ep) else showEpisodesDialog = false
                                    })
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isCurrent) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${ep.indexNumber?.let { "$it. " }.orEmpty()}${ep.name}",
                                    color = if (isCurrent) JellyfinColors.PrimaryLight else JellyfinColors.OnBackground,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isCurrent) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = JellyfinColors.PrimaryLight,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showEpisodesDialog = false }) {
                    Text("Cerrar", color = JellyfinColors.PrimaryLight, fontWeight = FontWeight.SemiBold)
                }
            },
        )
    }

    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    androidx.activity.compose.BackHandler {
        val now = System.currentTimeMillis()
        if (now - lastBackPressMs < 2000L) {
            onBack()
        } else {
            lastBackPressMs = now
            android.widget.Toast.makeText(context, "Pulsa atrás otra vez para salir", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    LaunchedEffect(sleepRemainingSec) {
        if (sleepRemainingSec <= 0L) return@LaunchedEffect
        delay(1000)
        val next = sleepRemainingSec - 1L
        sleepRemainingSec = next
        if (next == 0L) {
            exoPlayer.pause()
            showControls = true
            sleepTriggeredHint = "Temporizador finalizado — reproducción pausada"
        }
    }

    LaunchedEffect(exoPlayer) {
        com.carlos.jellyfinclient.data.remote.RemoteControlBus.commands.collect { cmd ->
            when (cmd) {
                com.carlos.jellyfinclient.data.remote.RemoteCommand.PlayPause -> {
                    if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                    showControls = true
                }
                com.carlos.jellyfinclient.data.remote.RemoteCommand.Pause -> {
                    exoPlayer.pause()
                    showControls = true
                }
                com.carlos.jellyfinclient.data.remote.RemoteCommand.Unpause -> {
                    exoPlayer.play()
                    showControls = true
                }
                com.carlos.jellyfinclient.data.remote.RemoteCommand.Stop -> onBack()
                com.carlos.jellyfinclient.data.remote.RemoteCommand.Rewind -> {
                    exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                    showControls = true
                }
                com.carlos.jellyfinclient.data.remote.RemoteCommand.FastForward -> {
                    val dur = exoPlayer.duration.coerceAtLeast(0L)
                    val target = exoPlayer.currentPosition + 10_000L
                    exoPlayer.seekTo(if (dur > 0L) target.coerceAtMost(dur) else target)
                    showControls = true
                }
                is com.carlos.jellyfinclient.data.remote.RemoteCommand.Seek -> {
                    exoPlayer.seekTo(cmd.positionMs.coerceAtLeast(0L))
                    showControls = true
                }
                com.carlos.jellyfinclient.data.remote.RemoteCommand.NextTrack -> {
                    nextEpisode?.let { next ->
                        activeItemId = next.id
                        activeStartMs = 0L
                    }
                }
                com.carlos.jellyfinclient.data.remote.RemoteCommand.PreviousTrack -> {
                    previousEpisode?.let { prev ->
                        activeItemId = prev.id
                        activeStartMs = 0L
                    }
                }
            }
        }
    }

    LaunchedEffect(sleepTriggeredHint) {
        if (sleepTriggeredHint != null) {
            delay(4000)
            sleepTriggeredHint = null
        }
    }

    if (showSleepDialog) {
        SleepTimerDialog(
            remainingSeconds = sleepRemainingSec,
            stopAtEndOfItem = sleepStopAtEnd,
            onSelect = { opt ->
                sleepRemainingSec = (opt.minutes ?: 0) * 60L
                sleepStopAtEnd = opt.stopAtEndOfItem
            },
            onDismiss = { showSleepDialog = false },
        )
    }

    if (showAudioDialog) {
        TrackSelectorDialog(
            title = "Pista de audio",
            tracks = extractTracks(currentTracks, C.TRACK_TYPE_AUDIO),
            includeDisable = false,
            onDismiss = { showAudioDialog = false },
            onSelect = { option ->
                if (option != null) {
                    val group = currentTracks.groups[option.groupIndex]
                    exoPlayer.trackSelectionParameters = exoPlayer.trackSelectionParameters
                        .buildUpon()
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
                        .build()
                    if (option.language.isNotBlank()) {
                        scope.launch { repository.savePreferredAudioLang(option.language) }
                    }
                }
                showAudioDialog = false
            },
        )
    }

    if (showSubtitleDialog) {
        TrackSelectorDialog(
            title = "Subtítulos",
            tracks = extractTracks(currentTracks, C.TRACK_TYPE_TEXT),
            includeDisable = true,
            onDismiss = { showSubtitleDialog = false },
            onSelect = { option ->
                val builder = exoPlayer.trackSelectionParameters.buildUpon()
                if (option == null) {
                    builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    scope.launch { repository.savePreferredSubtitleLang("off") }
                } else {
                    val group = currentTracks.groups[option.groupIndex]
                    builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
                    if (option.language.isNotBlank()) {
                        scope.launch { repository.savePreferredSubtitleLang(option.language) }
                    }
                }
                exoPlayer.trackSelectionParameters = builder.build()
                showSubtitleDialog = false
            },
        )
    }
}

@Composable
internal fun HoldToUnlockButton(
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = rememberCoroutineScope()
    var holdJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(Color.Black.copy(alpha = 0.65f))
            .border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(50))
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        holdJob?.cancel()
                        holdJob = scope.launch {
                            progress.animateTo(
                                targetValue = 1f,
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 1000,
                                    easing = androidx.compose.animation.core.LinearEasing,
                                ),
                            )
                            onUnlock()
                        }
                        tryAwaitRelease()
                        holdJob?.cancel()
                        if (progress.value < 0.99f) {
                            scope.launch {
                                progress.animateTo(0f, androidx.compose.animation.core.tween(180))
                            }
                        }
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        // Fill progress bar behind text
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(Color.Transparent),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(progress.value.coerceIn(0f, 1f))
                    .background(JellyfinColors.Primary.copy(alpha = 0.65f)),
            )
        }
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "Desbloquear",
                tint = Color.White,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = if (progress.value > 0.05f) "Mantén pulsado..." else "Mantén 1 s para desbloquear",
                style = MaterialTheme.typography.bodySmall.copy(
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                ),
            )
        }
    }
}

@Composable
internal fun GlassPillButton(
    icon: ImageVector?,
    label: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accent: Boolean = false,
) {
    Row(
        modifier = modifier
            .height(34.dp)
            .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = onClick)
            .clip(RoundedCornerShape(10.dp))
            .background(if (accent) JellyfinColors.PrimarySoft else Color.White.copy(alpha = 0.12f))
            .border(
                1.dp,
                if (accent) JellyfinColors.PrimaryLight else Color.White.copy(alpha = 0.16f),
                RoundedCornerShape(10.dp),
            )
            .padding(horizontal = if (label != null) 11.dp else 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (accent) JellyfinColors.PrimaryLight else Color.White,
                modifier = Modifier.size(16.dp),
            )
        }
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(
                    color = if (accent) JellyfinColors.PrimaryLight else Color.White,
                    fontWeight = FontWeight.Medium,
                ),
            )
        }
    }
}

@Composable
internal fun CinemaSeekBar(
    progress: Float,
    buffered: Float,
    isScrubbing: Boolean,
    onScrubStart: (Float) -> Unit,
    onScrubChange: (Float) -> Unit,
    onScrubEnd: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val trackHeight by animateDpAsState(
        targetValue = if (isScrubbing) 6.dp else 4.dp,
        animationSpec = tween(durationMillis = 120),
        label = "seekTrackHeight",
    )
    val thumbSize by animateDpAsState(
        targetValue = if (isScrubbing) 16.dp else 12.dp,
        animationSpec = tween(durationMillis = 120),
        label = "seekThumbSize",
    )

    BoxWithConstraints(
        modifier = modifier
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                    onScrubEnd(fraction)
                }
            }
            .pointerInput(Unit) {
                var latestFraction = progress
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        latestFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onScrubStart(latestFraction)
                    },
                    onDragEnd = { onScrubEnd(latestFraction) },
                    onDragCancel = { onScrubEnd(latestFraction) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        latestFraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                        onScrubChange(latestFraction)
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val widthPx = constraints.maxWidth.toFloat().coerceAtLeast(1f)
        val thumbOffsetX = (progress.coerceIn(0f, 1f) * widthPx).roundToInt()

        // Base track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackHeight)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.22f)),
        ) {
            // Buffered bar
            Box(
                modifier = Modifier
                    .fillMaxWidth(buffered.coerceIn(0f, 1f))
                    .height(trackHeight)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.34f)),
            )
            // Played bar
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.coerceIn(0f, 1f))
                    .height(trackHeight)
                    .clip(RoundedCornerShape(50))
                    .background(
                        Brush.horizontalGradient(
                            listOf(JellyfinColors.Primary, JellyfinColors.PrimaryLight)
                        )
                    ),
            )
        }
        // Thumb dot
        Box(
            modifier = Modifier
                .offset { IntOffset(thumbOffsetX - (thumbSize.toPx() / 2f).roundToInt(), 0) }
                .size(thumbSize)
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White),
        )
    }
}

private fun extractTracks(tracks: Tracks, trackType: Int): List<TrackOption> {
    val result = mutableListOf<TrackOption>()
    tracks.groups.forEachIndexed { gIdx, group ->
        if (group.type == trackType) {
            for (tIdx in 0 until group.length) {
                val format = group.getTrackFormat(tIdx)
                val label = listOfNotNull(
                    format.label,
                    format.language?.uppercase(),
                    format.sampleMimeType?.substringAfter('/'),
                ).joinToString(" • ").ifBlank { "Pista ${result.size + 1}" }
                result.add(
                    TrackOption(
                        label = label,
                        groupIndex = gIdx,
                        trackIndex = tIdx,
                        selected = group.isTrackSelected(tIdx),
                        language = format.language.orEmpty(),
                    )
                )
            }
        }
    }
    return result
}

@Composable
private fun TrackSelectorDialog(
    title: String,
    tracks: List<TrackOption>,
    includeDisable: Boolean,
    onDismiss: () -> Unit,
    onSelect: (TrackOption?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JellyfinColors.Surface,
        shape = RoundedCornerShape(20.dp),
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(color = JellyfinColors.OnBackground),
            )
        },
        text = {
            Column {
                if (includeDisable) {
                    val noneSelected = tracks.none { it.selected }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(null) }
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Desactivados",
                            color = if (noneSelected) JellyfinColors.PrimaryLight else JellyfinColors.OnSurfaceSecondary,
                            fontWeight = if (noneSelected) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                        )
                        if (noneSelected) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(18.dp))
                        }
                    }
                    HorizontalDivider(color = JellyfinColors.Border, thickness = 1.dp)
                }
                if (tracks.isEmpty()) {
                    Text(
                        text = "No hay pistas disponibles en este stream.",
                        color = JellyfinColors.Muted,
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                } else {
                    tracks.forEachIndexed { idx, opt ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelect(opt) }
                                .padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = opt.label,
                                color = if (opt.selected) JellyfinColors.PrimaryLight else JellyfinColors.OnBackground,
                                fontWeight = if (opt.selected) FontWeight.SemiBold else FontWeight.Normal,
                                modifier = Modifier.weight(1f),
                            )
                            if (opt.selected) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(18.dp))
                            }
                        }
                        if (idx < tracks.lastIndex) {
                            HorizontalDivider(color = JellyfinColors.Border, thickness = 0.5.dp)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = JellyfinColors.PrimaryLight, fontWeight = FontWeight.SemiBold)
            }
        },
    )
}
