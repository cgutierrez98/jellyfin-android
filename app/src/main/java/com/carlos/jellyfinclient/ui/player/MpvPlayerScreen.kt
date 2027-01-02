package com.carlos.jellyfinclient.ui.player

import android.content.Context
import android.media.AudioManager
import android.view.KeyEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.viewinterop.AndroidView
import com.carlos.jellyfinclient.PipState
import com.carlos.jellyfinclient.data.api.BaseItemDto
import com.carlos.jellyfinclient.data.api.MediaSegmentDto
import com.carlos.jellyfinclient.data.api.UrlUtils
import com.carlos.jellyfinclient.ui.components.tvFocusable
import com.carlos.jellyfinclient.ui.theme.JellyfinColors
import dev.jdtech.mpv.MPVLib
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private data class MpvTrack(
    val id: Int,
    val type: String, // "audio" or "sub"
    val label: String,
    val language: String,
    val selected: Boolean,
)

@Composable
fun MpvPlayerOverlay(
    url: String,
    externalSubtitleUrls: List<String> = emptyList(),
    title: String,
    subtitle: String?,
    token: String,
    startPositionMs: Long,
    subtitleScale: Float = 1.0f,
    subtitleBackground: Boolean = true,
    normalizeAudio: Boolean = false,
    autoSkipIntroCredits: Boolean = false,
    mediaSegments: List<MediaSegmentDto> = emptyList(),
    previousEpisode: BaseItemDto? = null,
    nextEpisode: BaseItemDto? = null,
    seasonEpisodes: List<BaseItemDto> = emptyList(),
    activeItemId: String = "",
    onSelectEpisode: (BaseItemDto) -> Unit = {},
    onPlaybackStarted: (positionMs: Long) -> Unit = {},
    onProgressReport: (positionMs: Long, durationMs: Long, isPaused: Boolean) -> Unit = { _, _, _ -> },
    onPlaybackCompleted: () -> Unit = {},
    onPositionChanged: (positionMs: Long, durationMs: Long) -> Unit,
    onBrightnessChanged: (Float) -> Unit = {},
    onSwitchToExo: (positionMs: Long) -> Unit,
    onBack: (positionMs: Long) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isInPipMode by PipState.isInPipMode.collectAsState()
    val mpvSpeeds = remember { listOf(0.75, 1.0, 1.25, 1.5, 2.0) }
    var speedIndex by remember { mutableIntStateOf(1) }
    var showControls by remember { mutableStateOf(true) }
    var controlsLocked by remember { mutableStateOf(false) }
    var isPaused by remember { mutableStateOf(false) }
    var useHwDec by remember { mutableStateOf(false) } // Default SW FFmpeg for maximum compatibility
    var isBuffering by remember { mutableStateOf(true) }
    var positionSec by remember { mutableDoubleStateOf((startPositionMs / 1000.0).coerceAtLeast(0.0)) }
    var durationSec by remember { mutableDoubleStateOf(0.0) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableStateOf(0f) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    var showAudioDialog by remember { mutableStateOf(false) }
    var showSubDialog by remember { mutableStateOf(false) }
    var subDelaySec by remember { mutableDoubleStateOf(0.0) }
    var showEpisodesDialog by remember { mutableStateOf(false) }
    var audioTracks by remember { mutableStateOf<List<MpvTrack>>(emptyList()) }
    var subTracks by remember { mutableStateOf<List<MpvTrack>>(emptyList()) }

    var showNextOverlay by remember { mutableStateOf(false) }
    var nextCountdown by remember { mutableIntStateOf(5) }
    var completionReported by remember(url) { mutableStateOf(false) }
    var eofHandled by remember(url) { mutableStateOf(false) }
    var hasSeenNotEof by remember(url) { mutableStateOf(false) }
    var sleepRemainingSec by remember { mutableLongStateOf(0L) }
    var sleepStopAtEnd by remember { mutableStateOf(false) }
    var showSleepDialog by remember { mutableStateOf(false) }

    var gestureHudLabel by remember { mutableStateOf<String?>(null) }
    var gestureHudIsBrightness by remember { mutableStateOf(true) }
    var doubleTapSeekBadge by remember { mutableStateOf<String?>(null) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val focusRequester = remember { FocusRequester() }
    val playPauseFocus = remember { FocusRequester() }

    val mpv = remember(context) {
        runCatching {
            val instance = MPVLib.create(context.applicationContext)
                ?: error("MPVLib.create devolvió null")
            instance.setOptionString("profile", "fast")
            instance.setOptionString("vo", "gpu")
            instance.setOptionString("gpu-context", "android")
            instance.setOptionString("opengl-es", "yes")
            instance.setOptionString("hwdec", "no")
            instance.setOptionString("hwdec-codecs", "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1")
            instance.setOptionString("ao", "audiotrack,opensles")
            instance.setOptionString("keep-open", "yes")
            instance.setOptionString("force-window", "yes")
            instance.setOptionString("subs-with-matching-audio", "no")
            instance.setOptionString("sub-scale", subtitleScale.coerceIn(0.8f, 1.6f).toString())
            instance.setOptionString("sub-back-color", if (subtitleBackground) "#AF000000" else "#00000000")
            val cm = context.getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager
            val isMetered = cm?.isActiveNetworkMetered == true
            instance.setOptionString("demuxer-max-bytes", if (isMetered) "16MiB" else "64MiB")
            instance.setOptionString("demuxer-max-back-bytes", if (isMetered) "8MiB" else "32MiB")
            if (normalizeAudio) {
                instance.setOptionString("af", "lavfi=[dynaudnorm]")
            }
            instance.setOptionString("ytdl", "no")
            // Never pass Authorization with commas: mpv splits http-header-fields on ','
            if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
                instance.setOptionString("http-header-fields", "X-Emby-Token: $token")
            }
            instance.init()
            instance
        }.onFailure {
            errorMsg = it.localizedMessage ?: "No se pudo inicializar libmpv"
        }.getOrNull()
    }

    DisposableEffect(context, mpv) {
        val receiver = object : android.content.BroadcastReceiver() {
            override fun onReceive(ctx: android.content.Context?, intent: android.content.Intent?) {
                if (intent?.action == android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                    runCatching { mpv?.setPropertyBoolean("pause", true) }
                    isPaused = true
                    showControls = true
                }
            }
        }
        val filter = android.content.IntentFilter(android.media.AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        runCatching { androidx.core.content.ContextCompat.registerReceiver(context, receiver, filter, androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED) }
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    var surfaceAttached by remember { mutableStateOf(false) }

    fun refreshTracks() {
        val instance = mpv ?: return
        runCatching {
            val count = instance.getPropertyInt("track-list/count") ?: 0
            val audios = mutableListOf<MpvTrack>()
            val subs = mutableListOf<MpvTrack>()
            for (i in 0 until count) {
                val type = instance.getPropertyString("track-list/$i/type") ?: continue
                val id = instance.getPropertyInt("track-list/$i/id") ?: continue
                val lang = instance.getPropertyString("track-list/$i/lang").orEmpty()
                val titleProp = instance.getPropertyString("track-list/$i/title").orEmpty()
                val selected = instance.getPropertyBoolean("track-list/$i/selected") ?: false
                val label = listOfNotNull(
                    titleProp.takeIf { it.isNotBlank() },
                    lang.uppercase().takeIf { it.isNotBlank() },
                ).joinToString(" • ").ifBlank { "Pista $id" }
                val track = MpvTrack(id = id, type = type, label = label, language = lang, selected = selected)
                when (type) {
                    "audio" -> audios.add(track)
                    "sub" -> subs.add(track)
                }
            }
            audioTracks = audios
            subTracks = subs
        }
    }

    DisposableEffect(mpv) {
        onDispose {
            runCatching { mpv?.command(arrayOf("stop")) }
            runCatching { mpv?.detachSurface() }
            runCatching { mpv?.destroy() }
        }
    }

    LaunchedEffect(mpv, surfaceAttached, url) {
        if (mpv != null && surfaceAttached) {
            completionReported = false
            eofHandled = false
            hasSeenNotEof = false
            showNextOverlay = false
            isBuffering = true
            errorMsg = null
            positionSec = (startPositionMs / 1000.0).coerceAtLeast(0.0)
            durationSec = 0.0
            audioTracks = emptyList()
            subTracks = emptyList()
            subDelaySec = 0.0
            if (url.isBlank()) {
                runCatching { mpv.command(arrayOf("stop")) }
                return@LaunchedEffect
            }
            runCatching {
                if (url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)) {
                    mpv.setOptionString("http-header-fields", "X-Emby-Token: $token")
                }
                val startSec = (startPositionMs / 1000.0).coerceAtLeast(0.0)
                if (startSec > 1.0) {
                    mpv.setOptionString("start", startSec.toString())
                } else {
                    mpv.setOptionString("start", "none")
                }
                mpv.setPropertyString("hwdec", if (useHwDec) "mediacodec-copy" else "no")
                mpv.command(arrayOf("loadfile", url, "replace"))
                mpv.setPropertyBoolean("pause", false)
                onPlaybackStarted(startPositionMs)
                // Attach external/offline subtitles once file is queued
                externalSubtitleUrls.forEach { subUrl ->
                    runCatching { mpv.command(arrayOf("sub-add", subUrl, "auto")) }
                }
            }.onFailure {
                errorMsg = it.localizedMessage ?: "Error al cargar el vídeo en libmpv"
            }
        }
    }

    LaunchedEffect(mpv, useHwDec) {
        if (mpv != null) {
            runCatching {
                mpv.setPropertyString("hwdec", if (useHwDec) "mediacodec-copy" else "no")
            }
        }
    }

    // Keep mobile PiP params + RemoteActions synced for libmpv too
    DisposableEffect(isPaused, isBuffering) {
        val activity = context.findActivity()
        val isPlaying = !isPaused
        val active = isPlaying || isBuffering
        PipState.isVideoActive = active
        PipState.isPlaying = isPlaying
        if (activity != null) {
            runCatching {
                activity.setPictureInPictureParams(
                    PipState.buildParams(activity, isPlaying = isPlaying, autoEnter = active)
                )
            }
        }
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

    LaunchedEffect(mpv) {
        if (mpv == null) return@LaunchedEffect
        PipState.commands.collect { command ->
            when (command) {
                PipState.CONTROL_REWIND -> runCatching { mpv.command(arrayOf("seek", "-10", "relative")) }
                PipState.CONTROL_FORWARD -> runCatching { mpv.command(arrayOf("seek", "10", "relative")) }
                PipState.CONTROL_TOGGLE -> {
                    val next = !isPaused
                    runCatching { mpv.setPropertyBoolean("pause", next) }
                    isPaused = next
                }
            }
        }
    }

    LaunchedEffect(doubleTapSeekBadge) {
        if (doubleTapSeekBadge != null) {
            delay(750)
            doubleTapSeekBadge = null
        }
    }

    // Poll playback state from libmpv + report progress to Jellyfin every ~10s
    LaunchedEffect(mpv, url) {
        var tick = 0
        while (mpv != null) {
            delay(500)
            runCatching {
                val pos = mpv.getPropertyDouble("time-pos")
                val dur = mpv.getPropertyDouble("duration")
                val paused = mpv.getPropertyBoolean("pause") ?: false
                val buffering = mpv.getPropertyBoolean("paused-for-cache") ?: false
                val eof = mpv.getPropertyBoolean("eof-reached") ?: false
                if (!eof) {
                    hasSeenNotEof = true
                }
                if (!isSeeking && pos != null) positionSec = pos.coerceAtLeast(0.0)
                if (dur != null && dur > 0.0) durationSec = dur
                isPaused = paused
                isBuffering = buffering || (dur == null && errorMsg == null)
                val posMs = (positionSec * 1000).toLong()
                val durMs = (durationSec * 1000).toLong()
                onPositionChanged(posMs, durMs)

                tick++
                if (tick % 20 == 0 && dur != null && dur > 0.0) {
                    onProgressReport(posMs, durMs, paused)
                }
                if (hasSeenNotEof && durMs > 0L) {
                    if ((eof || posMs >= (durMs * 0.96).toLong()) && !completionReported) {
                        completionReported = true
                        onPlaybackCompleted()
                    }
                    if (eof && !eofHandled) {
                        eofHandled = true
                        if (sleepStopAtEnd) {
                            sleepStopAtEnd = false
                        } else if (nextEpisode != null) {
                            nextCountdown = 5
                            showNextOverlay = true
                            showControls = false
                        }
                    }
                }
            }
        }
    }

    // Auto-next countdown
    LaunchedEffect(showNextOverlay, nextEpisode?.id) {
        if (showNextOverlay && nextEpisode != null) {
            while (nextCountdown > 0) {
                delay(1_000)
                nextCountdown--
            }
            showNextOverlay = false
            onSelectEpisode(nextEpisode)
        }
    }

    LaunchedEffect(showControls, isPaused, isSeeking, showAudioDialog, showSubDialog, showEpisodesDialog, lastInteractionMs) {
        if (showControls && !isPaused && !isSeeking && !showAudioDialog && !showSubDialog && !showEpisodesDialog) {
            delay(4_500)
            showControls = false
        }
    }

    LaunchedEffect(showControls) {
        delay(60)
        runCatching {
            if (showControls) playPauseFocus.requestFocus() else focusRequester.requestFocus()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                lastInteractionMs = System.currentTimeMillis()
                when (keyEvent.nativeKeyEvent.keyCode) {
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    KeyEvent.KEYCODE_SPACE -> {
                        val next = !isPaused
                        runCatching { mpv?.setPropertyBoolean("pause", next) }
                        isPaused = next
                        showControls = true
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_REWIND -> {
                        runCatching { mpv?.command(arrayOf("seek", "-10", "relative")) }
                        doubleTapSeekBadge = "-10 s"
                        true
                    }
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                        runCatching { mpv?.command(arrayOf("seek", "10", "relative")) }
                        doubleTapSeekBadge = "+10 s"
                        true
                    }
                    KeyEvent.KEYCODE_DPAD_CENTER,
                    KeyEvent.KEYCODE_ENTER -> {
                        if (!showControls && !showNextOverlay) {
                            showControls = true
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                        if (!showControls) {
                            runCatching { mpv?.command(arrayOf("seek", "-10", "relative")) }
                            doubleTapSeekBadge = "-10 s"
                            true
                        } else false
                    }
                    KeyEvent.KEYCODE_DPAD_RIGHT -> {
                        if (!showControls) {
                            runCatching { mpv?.command(arrayOf("seek", "10", "relative")) }
                            doubleTapSeekBadge = "+10 s"
                            true
                        } else false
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
                SurfaceView(ctx).apply {
                    keepScreenOn = true
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT,
                    )
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            mpv?.let {
                                runCatching {
                                    it.attachSurface(holder.surface)
                                    it.setPropertyString("vo", "gpu")
                                    it.setPropertyString("force-window", "yes")
                                    surfaceAttached = true
                                }
                            }
                        }

                        override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                            mpv?.let {
                                runCatching {
                                    it.setPropertyString("android-surface-size", "${width}x$height")
                                }
                            }
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            surfaceAttached = false
                            mpv?.let {
                                runCatching {
                                    it.setPropertyString("vo", "null")
                                    it.detachSurface()
                                }
                            }
                        }
                    })
                }
            },
            modifier = Modifier.fillMaxSize(),
        )

        if (isBuffering && errorMsg == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(
                    color = JellyfinColors.PrimaryLight,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp),
                )
            }
        }

        AnimatedVisibility(
            visible = doubleTapSeekBadge != null,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(JellyfinColors.Glass)
                    .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(50))
                    .padding(horizontal = 20.dp, vertical = 10.dp),
            ) {
                Text(doubleTapSeekBadge.orEmpty(), color = Color.White, fontWeight = FontWeight.Bold)
            }
        }

        gestureHudLabel?.let { label ->
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
                    .clip(RoundedCornerShape(50))
                    .background(JellyfinColors.Glass)
                    .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(50))
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = if (gestureHudIsBrightness) Icons.Rounded.BrightnessMedium else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Text(label, color = Color.White, fontWeight = FontWeight.SemiBold)
            }
        }

        errorMsg?.let { msg ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(JellyfinColors.Glass)
                    .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(16.dp))
                    .padding(horizontal = 24.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(msg, color = JellyfinColors.Error, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .tvFocusable(
                            shape = RoundedCornerShape(10.dp),
                            onClick = { onSwitchToExo((positionSec * 1000).toLong()) },
                        )
                        .clip(RoundedCornerShape(10.dp))
                        .background(JellyfinColors.Primary)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text("Volver a ExoPlayer", color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Touch gestures when controls are hidden
        if (!controlsLocked && !showControls && errorMsg == null && !showNextOverlay) {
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
                                    runCatching { mpv?.command(arrayOf("seek", "-10", "relative")) }
                                    doubleTapSeekBadge = "-10 s"
                                },
                            )
                        }
                        .pointerInput(Unit) {
                            detectVerticalDragGestures(
                                onDragEnd = {
                                    gestureHudLabel = null
                                    val saved = context.findActivity()?.window?.attributes?.screenBrightness ?: -1f
                                    if (saved in 0.05f..1f) onBrightnessChanged(saved)
                                },
                                onDragCancel = { gestureHudLabel = null },
                                onVerticalDrag = { _, dragAmount ->
                                    val win = context.findActivity()?.window ?: return@detectVerticalDragGestures
                                    val cur = if (win.attributes.screenBrightness < 0f) 0.5f else win.attributes.screenBrightness
                                    val next = (cur - dragAmount / 700f).coerceIn(0.05f, 1f)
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
                            detectTapGestures(onTap = {
                                lastInteractionMs = System.currentTimeMillis()
                                showControls = true
                            })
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
                                    runCatching { mpv?.command(arrayOf("seek", "10", "relative")) }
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
                                    if (abs(accum) > 45f) {
                                        val delta = if (accum > 0) 1 else -1
                                        accum = 0f
                                        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                                        val next = (cur + delta).coerceIn(0, maxVol)
                                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                                        gestureHudIsBrightness = false
                                        gestureHudLabel = "${next * 100 / maxVol}%"
                                    }
                                },
                            )
                        },
                )
            }
        }

        // Locked indicator pill
        if (controlsLocked && !isInPipMode) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp),
            ) {
                HoldToUnlockButton(onUnlock = { controlsLocked = false })
            }
        }

        AnimatedVisibility(
            visible = showControls && !controlsLocked && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.78f),
                                Color.Black.copy(alpha = 0.15f),
                                Color.Black.copy(alpha = 0.15f),
                                Color.Black.copy(alpha = 0.86f),
                            )
                        )
                    ),
            ) {
                // Top bar (exact visual match with ExoPlayer)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .tvFocusable(shape = CircleShape, onClick = { onBack((positionSec * 1000).toLong()) })
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Volver", tint = Color.White)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (!subtitle.isNullOrBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall.copy(color = JellyfinColors.OnSurfaceSecondary),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = "MPV ${if (useHwDec) "HW" else "SW"}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    color = JellyfinColors.PrimaryLight,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(JellyfinColors.PrimarySoft)
                                    .border(1.dp, JellyfinColors.Primary.copy(alpha = 0.5f), RoundedCornerShape(50))
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                    GlassPillButton(
                        icon = null,
                        label = "${mpvSpeeds[speedIndex]}x",
                        onClick = {
                            speedIndex = (speedIndex + 1) % mpvSpeeds.size
                            runCatching { mpv?.setPropertyDouble("speed", mpvSpeeds[speedIndex]) }
                        },
                    )
                    GlassPillButton(
                        icon = null,
                        label = if (useHwDec) "HW" else "SW",
                        onClick = { useHwDec = !useHwDec },
                    )
                    GlassPillButton(
                        icon = null,
                        label = "ExoPlayer",
                        onClick = { onSwitchToExo((positionSec * 1000).toLong()) },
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
                                        PipState.buildParams(act, isPlaying = !isPaused, autoEnter = !isPaused)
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

                // Center controls (exact visual match with ExoPlayer)
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .tvFocusable(shape = CircleShape, onClick = { runCatching { mpv?.command(arrayOf("seek", "-10", "relative")) } })
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .shadow(16.dp, CircleShape)
                            .focusRequester(playPauseFocus)
                            .tvFocusable(shape = CircleShape, onClick = {
                                val next = !isPaused
                                runCatching { mpv?.setPropertyBoolean("pause", next) }
                                isPaused = next
                            })
                            .clip(CircleShape)
                            .background(Color.White),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = "Play/Pausa",
                            tint = Color.Black,
                            modifier = Modifier.size(40.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .tvFocusable(shape = CircleShape, onClick = { runCatching { mpv?.command(arrayOf("seek", "10", "relative")) } })
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.12f))
                            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                }

                // Bottom bar with exact same CinemaSeekBar + GlassPillButton row
                val currentPosMs = (positionSec * 1000).toLong()
                val totalDurMs = (durationSec * 1000).toLong()
                val progress = if (isSeeking) seekFraction else if (durationSec > 0.0) (positionSec / durationSec).toFloat().coerceIn(0f, 1f) else 0f

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = UrlUtils.formatDurationMs(if (isSeeking) (totalDurMs * seekFraction).toLong() else currentPosMs),
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White,
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                        CinemaSeekBar(
                            progress = progress,
                            buffered = progress,
                            isScrubbing = isSeeking,
                            onScrubStart = { frac ->
                                isSeeking = true
                                seekFraction = frac
                            },
                            onScrubChange = { frac ->
                                seekFraction = frac
                            },
                            onScrubEnd = { frac ->
                                val targetSec = durationSec * frac
                                if (durationSec > 0.0) {
                                    runCatching { mpv?.command(arrayOf("seek", targetSec.toString(), "absolute")) }
                                    positionSec = targetSec
                                }
                                isSeeking = false
                            },
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = if (totalDurMs > 0) "-${UrlUtils.formatDurationMs((totalDurMs - currentPosMs).coerceAtLeast(0L))}" else "--:--",
                            style = MaterialTheme.typography.labelMedium.copy(
                                color = Color.White.copy(alpha = 0.85f),
                                fontWeight = FontWeight.Medium,
                            ),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (previousEpisode != null) {
                            GlassPillButton(Icons.Rounded.SkipPrevious, "Anterior", { onSelectEpisode(previousEpisode) })
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        if (seasonEpisodes.isNotEmpty()) {
                            GlassPillButton(Icons.Rounded.VideoLibrary, "Episodios", { showEpisodesDialog = true })
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        if (nextEpisode != null) {
                            GlassPillButton(Icons.Rounded.SkipNext, "Siguiente", { onSelectEpisode(nextEpisode) })
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        GlassPillButton(Icons.Rounded.Audiotrack, "Audio", {
                            refreshTracks()
                            showAudioDialog = true
                        })
                        Spacer(modifier = Modifier.width(8.dp))
                        GlassPillButton(Icons.Rounded.Subtitles, "Subtítulos", {
                            refreshTracks()
                            showSubDialog = true
                        })
                    }
                }
            }
        }

        // Skip Intro / Outro / Recap button for libmpv
        val activeSegment = mediaSegments.firstOrNull { seg ->
            val t = seg.type.lowercase()
            val startMs = UrlUtils.ticksToMs(seg.startTicks)
            val endMs = UrlUtils.ticksToMs(seg.endTicks)
            val curMs = (positionSec * 1000).toLong()
            (t.contains("intro") || t.contains("outro") || t.contains("recap") || t.contains("credits")) &&
                endMs > startMs && curMs in startMs..(endMs - 1_500L)
        }
        var lastAutoSkippedKey by remember(url) { mutableStateOf<String?>(null) }
        LaunchedEffect(activeSegment?.startTicks, activeSegment?.endTicks, autoSkipIntroCredits, showNextOverlay) {
            val seg = activeSegment ?: return@LaunchedEffect
            if (!autoSkipIntroCredits || showNextOverlay) return@LaunchedEffect
            val key = "${seg.type}:${seg.startTicks}:${seg.endTicks}"
            if (lastAutoSkippedKey != key) {
                lastAutoSkippedKey = key
                val targetSec = UrlUtils.ticksToMs(seg.endTicks) / 1000.0
                runCatching { mpv?.command(arrayOf("seek", targetSec.toString(), "absolute")) }
                positionSec = targetSec
            }
        }
        AnimatedVisibility(
            visible = activeSegment != null && !isInPipMode && !showNextOverlay,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 24.dp, bottom = if (showControls) 96.dp else 28.dp),
        ) {
            activeSegment?.let { seg ->
                val label = when (seg.type.lowercase()) {
                    "intro" -> "Saltar intro"
                    "outro" -> "Saltar créditos"
                    "recap" -> "Saltar resumen"
                    else -> "Saltar"
                }
                Box(
                    modifier = Modifier
                        .tvFocusable(shape = RoundedCornerShape(10.dp), onClick = {
                            val targetSec = UrlUtils.ticksToMs(seg.endTicks) / 1000.0
                            runCatching { mpv?.command(arrayOf("seek", targetSec.toString(), "absolute")) }
                            positionSec = targetSec
                        })
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color.White)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(label, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Auto-next overlay
        AnimatedVisibility(
            visible = showNextOverlay && nextEpisode != null,
            enter = fadeIn() + slideInVertically { it / 3 },
            exit = fadeOut() + slideOutVertically { it / 3 },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 28.dp, bottom = 28.dp),
        ) {
            val next = nextEpisode ?: return@AnimatedVisibility
            Column(
                modifier = Modifier
                    .width(290.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(JellyfinColors.Glass)
                    .border(1.dp, JellyfinColors.BorderStrong, RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Siguiente episodio en ${nextCountdown}s", color = JellyfinColors.PrimaryLight, fontWeight = FontWeight.Bold)
                Text(next.name, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = {
                                showNextOverlay = false
                                onSelectEpisode(next)
                            })
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White)
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) { Text("Reproducir ya", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 12.sp) }
                    Box(
                        modifier = Modifier
                            .tvFocusable(shape = RoundedCornerShape(8.dp), onClick = { showNextOverlay = false })
                            .clip(RoundedCornerShape(8.dp))
                            .background(JellyfinColors.SurfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                    ) { Text("Cancelar", color = Color.White, fontSize = 12.sp) }
                }
            }
        }

        var lastBackPressMs by remember { mutableLongStateOf(0L) }
        androidx.activity.compose.BackHandler {
            val now = System.currentTimeMillis()
            if (now - lastBackPressMs < 2000L) {
                onBack((positionSec * 1000).toLong())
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
                runCatching { mpv?.setPropertyBoolean("pause", true) }
                isPaused = true
                showControls = true
            }
        }

        LaunchedEffect(mpv) {
            com.carlos.jellyfinclient.data.remote.RemoteControlBus.commands.collect { cmd ->
                when (cmd) {
                    com.carlos.jellyfinclient.data.remote.RemoteCommand.PlayPause -> {
                        val next = !isPaused
                        runCatching { mpv?.setPropertyBoolean("pause", next) }
                        isPaused = next
                        showControls = true
                    }
                    com.carlos.jellyfinclient.data.remote.RemoteCommand.Pause -> {
                        runCatching { mpv?.setPropertyBoolean("pause", true) }
                        isPaused = true
                        showControls = true
                    }
                    com.carlos.jellyfinclient.data.remote.RemoteCommand.Unpause -> {
                        runCatching { mpv?.setPropertyBoolean("pause", false) }
                        isPaused = false
                        showControls = true
                    }
                    com.carlos.jellyfinclient.data.remote.RemoteCommand.Stop -> {
                        onBack((positionSec * 1000).toLong())
                    }
                    com.carlos.jellyfinclient.data.remote.RemoteCommand.Rewind -> {
                        runCatching { mpv?.command(arrayOf("seek", "-10", "relative")) }
                        showControls = true
                    }
                    com.carlos.jellyfinclient.data.remote.RemoteCommand.FastForward -> {
                        runCatching { mpv?.command(arrayOf("seek", "10", "relative")) }
                        showControls = true
                    }
                    is com.carlos.jellyfinclient.data.remote.RemoteCommand.Seek -> {
                        val sec = cmd.positionMs / 1000.0
                        runCatching { mpv?.command(arrayOf("seek", sec.toString(), "absolute")) }
                        showControls = true
                    }
                    com.carlos.jellyfinclient.data.remote.RemoteCommand.NextTrack -> {
                        nextEpisode?.let { onSelectEpisode(it) }
                    }
                    com.carlos.jellyfinclient.data.remote.RemoteCommand.PreviousTrack -> {
                        previousEpisode?.let { onSelectEpisode(it) }
                    }
                }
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
            MpvTrackDialog(
                title = "Pista de audio",
                tracks = audioTracks,
                allowDisable = false,
                onSelect = { id ->
                    runCatching { mpv?.setPropertyInt("aid", id) }
                    showAudioDialog = false
                },
                onDisable = {},
                onDismiss = { showAudioDialog = false },
            )
        }
        if (showSubDialog) {
            MpvTrackDialog(
                title = "Subtítulos",
                tracks = subTracks,
                allowDisable = true,
                subDelaySec = subDelaySec,
                onAdjustSubDelay = { delta ->
                    val next = if (delta == 0.0) 0.0 else (subDelaySec + delta).coerceIn(-10.0, 10.0)
                    subDelaySec = next
                    runCatching { mpv?.setPropertyDouble("sub-delay", next) }
                },
                onSelect = { id ->
                    runCatching { mpv?.setPropertyInt("sid", id) }
                    showSubDialog = false
                },
                onDisable = {
                    runCatching { mpv?.setPropertyString("sid", "no") }
                    showSubDialog = false
                },
                onDismiss = { showSubDialog = false },
            )
        }
        if (showEpisodesDialog) {
            AlertDialog(
                onDismissRequest = { showEpisodesDialog = false },
                containerColor = JellyfinColors.Surface,
                title = { Text("Episodios", color = Color.White) },
                text = {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.height(260.dp),
                    ) {
                        items(seasonEpisodes, key = { it.id }) { ep ->
                            val isCurrent = ep.id == activeItemId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isCurrent) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                                    .clickable {
                                        showEpisodesDialog = false
                                        onSelectEpisode(ep)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "${ep.indexNumber ?: ""}. ${ep.name}",
                                    color = if (isCurrent) JellyfinColors.PrimaryLight else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                if (isCurrent) {
                                    Icon(Icons.Rounded.Check, contentDescription = null, tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { showEpisodesDialog = false }) {
                        Text("Cerrar", color = JellyfinColors.PrimaryLight)
                    }
                },
            )
        }
    }
}

@Composable
private fun MpvTrackDialog(
    title: String,
    tracks: List<MpvTrack>,
    allowDisable: Boolean,
    subDelaySec: Double? = null,
    onAdjustSubDelay: ((Double) -> Unit)? = null,
    onSelect: (Int) -> Unit,
    onDisable: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = JellyfinColors.Surface,
        title = { Text(title, color = Color.White) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (subDelaySec != null && onAdjustSubDelay != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(JellyfinColors.SurfaceElevated)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Desfase: %.1fs".format(subDelaySec),
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(JellyfinColors.PrimarySoft)
                                    .clickable { onAdjustSubDelay(-0.5) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) { Text("-0.5s", color = JellyfinColors.PrimaryLight, fontSize = 12.sp) }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(JellyfinColors.Surface)
                                    .clickable { onAdjustSubDelay(0.0) }
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                            ) { Text("0s", color = Color.White, fontSize = 12.sp) }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(JellyfinColors.PrimarySoft)
                                    .clickable { onAdjustSubDelay(0.5) }
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                            ) { Text("+0.5s", color = JellyfinColors.PrimaryLight, fontSize = 12.sp) }
                        }
                    }
                }
                if (allowDisable) {
                    val noneSelected = tracks.none { it.selected }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (noneSelected) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                            .clickable { onDisable() }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Desactivados", color = if (noneSelected) JellyfinColors.PrimaryLight else Color.White, modifier = Modifier.weight(1f))
                        if (noneSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(16.dp))
                    }
                }
                if (tracks.isEmpty()) {
                    Text("No hay pistas disponibles", color = JellyfinColors.Muted, style = MaterialTheme.typography.bodySmall)
                } else {
                    tracks.forEach { t ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (t.selected) JellyfinColors.PrimarySoft else JellyfinColors.SurfaceElevated)
                                .clickable { onSelect(t.id) }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(t.label, color = if (t.selected) JellyfinColors.PrimaryLight else Color.White, modifier = Modifier.weight(1f))
                            if (t.selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = JellyfinColors.PrimaryLight, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cerrar", color = JellyfinColors.PrimaryLight)
            }
        },
    )
}
